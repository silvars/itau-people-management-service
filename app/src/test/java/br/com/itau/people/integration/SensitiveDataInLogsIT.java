package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.itau.people.domain.employee.Email;
import br.com.itau.people.domain.employee.Employee;
import br.com.itau.people.domain.employee.EmployeeEmailAlreadyRegisteredException;
import br.com.itau.people.domain.employee.EmployeeId;
import br.com.itau.people.domain.employee.EmployeeRepository;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.employee.PersonName;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fase 5, etapa 5.1 (gap B4, RN-11): nenhum log, em nenhum nível capturado (mensagem, MDC e a pilha
 * com todas as causas), pode conter nome ou e-mail de pessoa. Todos os dados são sintéticos.
 *
 * <p>Os dois primeiros testes miram um vazamento <b>provável</b>: o PostgreSQL inclui o valor da
 * chave na mensagem de violação de unicidade ({@code Detail: Key (email)=(…) already exists}), e a
 * infraestrutura (Hibernate e o advice de erros inesperados) registra essas mensagens.
 *
 * <ol>
 *   <li>perda da corrida por e-mail: a violação real do banco, produzida diretamente no repositório
 *       (sem a verificação prévia, que na corrida já passou), traduzida para a exceção de negócio;
 *   <li>erro inesperado de banco que chega ao advice: o 500 é genérico para o cliente, mas o log
 *       registra a exceção original.
 * </ol>
 *
 * Se confirmados, ficam vermelhos e são a evidência do gap (a correção é da etapa 5.2). O terceiro
 * teste é uma salvaguarda dos caminhos de erro comuns e deve passar. Os testes só afirmam a
 * ausência: a mensagem de falha lista os loggers, nunca o conteúdo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(SensitiveDataInLogsIT.DatabaseBoomController.class)
class SensitiveDataInLogsIT extends AbstractPostgresIT {

  private static final String RACE_EMAIL = "zelia.corrida@example.test";
  private static final String LEAKED_EMAIL = "zelia.vazada@example.test";
  private static final String FLOW_NAME = "Zelia Fluxo Sintetica";
  private static final String FLOW_EMAIL = "zelia.fluxo@example.test";
  private static final String INVALID_EMAIL = "pii-invalido-sintetico";

  @RestController
  static class DatabaseBoomController {

    /** Imita a mensagem real do PostgreSQL para violação de unicidade, com o valor da chave. */
    @GetMapping("/test-only/db-boom")
    String databaseBoom() {
      throw new DataIntegrityViolationException(
          "could not execute statement [ERROR: duplicate key value violates unique constraint"
              + " \"uk_employees_email\"\n  Detail: Key (email)=("
              + LEAKED_EMAIL
              + ") already exists.]");
    }
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;
  @Autowired EmployeeRepository employees;

  private UUID departmentId;
  private UUID positionId;

  @BeforeEach
  void prepare() {
    EmployeeFixtures.clean(jdbc);
    departmentId = EmployeeFixtures.department(jdbc, "Recursos Humanos", "RH001");
    positionId = EmployeeFixtures.position(jdbc, "Analista de Pessoas", "PLENO");
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  @Test
  void losingTheEmailRaceAtTheDatabaseDoesNotLeakTheEmailIntoAnyLog() {
    employees.save(employee(RACE_EMAIL));
    Employee loser = employee(RACE_EMAIL);

    try (LogCapture logs = LogCapture.all()) {
      assertThatThrownBy(() -> employees.save(loser))
          .isInstanceOf(EmployeeEmailAlreadyRegisteredException.class);

      assertNoPersonalData(logs, RACE_EMAIL, "zelia.corrida");
    }
  }

  @Test
  void anUnexpectedDatabaseErrorIsLoggedWithoutTheValuesTheDatabaseEchoed() throws Exception {
    try (LogCapture logs = LogCapture.all()) {
      mvc.perform(get("/test-only/db-boom")).andExpect(status().isInternalServerError());

      assertThat(logs.events()).as("o erro inesperado é registrado").isNotEmpty();
      assertNoPersonalData(logs, LEAKED_EMAIL, "zelia.vazada");
    }
  }

  @Test
  void theCommonErrorPathsOfTheApiNeverLogNamesOrEmails() throws Exception {
    try (LogCapture logs = LogCapture.all()) {
      String created =
          postEmployee(json(FLOW_EMAIL))
              .andExpect(status().isCreated())
              .andReturn()
              .getResponse()
              .getContentAsString();
      String id = JsonPath.read(created, "$.id");

      postEmployee(json(FLOW_EMAIL)).andExpect(status().isConflict());
      postEmployee(json(INVALID_EMAIL)).andExpect(status().isBadRequest());
      postEmployee(
              json("zelia.outra@example.test")
                  .replace(departmentId.toString(), UUID.randomUUID().toString()))
          .andExpect(status().isUnprocessableEntity());
      mvc.perform(get("/employees/search").param("department", "Recursos Humanos"))
          .andExpect(status().isOk());
      mvc.perform(delete("/employees/" + id)).andExpect(status().isNoContent());

      assertThat(logs.events()).as("o fluxo registra logs").isNotEmpty();
      assertNoPersonalData(
          logs, FLOW_NAME, FLOW_EMAIL, "zelia.fluxo", INVALID_EMAIL, "zelia.outra");
    }
  }

  private ResultActions postEmployee(String json) throws Exception {
    return mvc.perform(post("/employees").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private Employee employee(String email) {
    return Employee.restore(
        new EmployeeId(UUID.randomUUID()),
        new PersonName("Zelia Sintetica"),
        new Email(email),
        new DepartmentId(departmentId),
        new PositionId(positionId),
        EmployeeStatus.ACTIVE,
        Instant.now().truncatedTo(ChronoUnit.MICROS));
  }

  private String json(String email) {
    return ("{\"name\":\"%s\",\"email\":\"%s\",\"departmentId\":\"%s\",\"positionId\":\"%s\"}")
        .formatted(FLOW_NAME, email, departmentId, positionId);
  }

  private static void assertNoPersonalData(LogCapture logs, String... forbidden) {
    List<String> leaks = new ArrayList<>();
    for (ILoggingEvent event : logs.events()) {
      IThrowableProxy throwable = event.getThrowableProxy();
      String everything =
          event.getFormattedMessage()
              + " "
              + event.getMDCPropertyMap()
              + " "
              + (throwable == null ? "" : ThrowableProxyUtil.asString(throwable));
      for (String value : forbidden) {
        if (everything.contains(value)) {
          leaks.add("%s %s".formatted(event.getLevel(), event.getLoggerName()));
          break;
        }
      }
    }
    assertThat(leaks).as("logs (nível e logger) que contêm dado pessoal (RN-11)").isEmpty();
  }
}
