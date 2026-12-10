package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UnexpectedErrorIT.BoomController.class)
class UnexpectedErrorIT extends AbstractPostgresIT {

  @RestController
  static class BoomController {
    @GetMapping("/test-only/domain-boom")
    String domainBoom() {
      throw new br.com.itau.people.domain.shared.DomainException(
          "regra-de-dominio-sem-mapeamento") {};
    }

    @GetMapping("/test-only/boom")
    String boom() {
      throw new IllegalStateException("detalhe-interno-que-nao-pode-vazar");
    }
  }

  @Autowired MockMvc mvc;

  /** O advice é pacote-privado em {@code interfaces}: o logger é pelo nome. */
  private static final String HANDLER_LOGGER =
      "br.com.itau.people.interfaces.rest.shared.ApiExceptionHandler";

  @Test
  void unexpectedFailureIsAGenericProblemDetailWithoutLeakingInternals() throws Exception {
    mvc.perform(get("/test-only/boom"))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(
            jsonPath("$.type").value("https://people-management.example/problems/internal-error"))
        .andExpect(jsonPath("$.instance").value("/test-only/boom"))
        .andExpect(content().string(Matchers.not(Matchers.containsString("detalhe-interno"))));
  }

  @Test
  void aDomainExceptionThatReachedTheInterfaceIsAnUnexpectedErrorNotABusinessResponse()
      throws Exception {
    mvc.perform(get("/test-only/domain-boom"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(content().string(Matchers.not(Matchers.containsString("regra-de-dominio"))));
  }

  /**
   * ADR-0019: o 500 é genérico para o cliente (só os campos do contrato, com o {@code
   * correlationId}) e, para quem opera, é registrado uma única vez com a pilha e a mesma correlação
   * — é por ela que o cliente e o log se encontram.
   */
  @Test
  void theUnexpectedErrorCarriesTheCorrelationAndIsLoggedOnceWithItsStackTrace() throws Exception {
    try (LogCapture logs = LogCapture.of(HANDLER_LOGGER)) {
      MvcResult result =
          mvc.perform(get("/test-only/boom").header("X-Correlation-ID", "boom-corr-1"))
              .andExpect(status().isInternalServerError())
              .andExpect(jsonPath("$.correlationId").value("boom-corr-1"))
              .andReturn();

      Map<String, Object> body = JsonPath.read(result.getResponse().getContentAsString(), "$");
      assertThat(body.keySet())
          .containsExactlyInAnyOrder(
              "type", "title", "status", "detail", "instance", "code", "correlationId");
      assertThat(result.getResponse().getHeader("X-Correlation-ID")).isEqualTo("boom-corr-1");

      assertThat(logs.events()).hasSize(1);
      ILoggingEvent logged = logs.events().get(0);
      assertThat(logged.getLevel()).isEqualTo(Level.ERROR);
      assertThat(logged.getMDCPropertyMap()).containsEntry("correlationId", "boom-corr-1");
      assertThat(logged.getThrowableProxy()).as("pilha no log, nunca na resposta").isNotNull();
    }
  }
}
