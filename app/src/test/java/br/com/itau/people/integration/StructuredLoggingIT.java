package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.encoder.Encoder;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Logging estruturado (ADR-0014, ADR-0019): com {@code logging.structured.format.console=ecs} (o
 * que o perfil {@code docker} configura) cada log sai como uma linha JSON com carimbo de tempo,
 * severidade, logger, serviço, ambiente, mensagem e o {@code correlationId} do MDC. O formato vem
 * do suporte nativo do Spring Boot.
 *
 * <p><b>Por que não {@code CapturedOutput}</b>: o {@code LoggerContext} do Logback é único por JVM
 * e o Spring Test reutiliza contextos em cache entre dezenas de classes de IT; depender da saída
 * capturada do console tornaria o teste sensível à ordem entre a (re)inicialização do logging deste
 * contexto e a instalação do {@code System.out} pelo JUnit. Em vez disso: {@link LogCapture} pega o
 * {@link ILoggingEvent} <b>real</b> (com seu MDC) emitido pela chamada HTTP, e o {@link Encoder}
 * configurado pelo Boot para o {@link ConsoleAppender} deste contexto o codifica — prova o mesmo
 * contrato sem depender da ordem de inicialização do console.
 *
 * <p><b>Por que o {@code @BeforeAll}/{@code @AfterAll} abaixo</b>: {@code LogbackLoggingSystem}
 * (Spring Boot) só reconfigura o {@code LoggerContext} (console, encoder) da <b>primeira vez</b> em
 * que o vê nesta JVM — confirmado por bytecode: {@code isAlreadyInitialized(ctx)} é {@code
 * ctx.getObject("org.springframework.boot.logging.LoggingSystem") != null}, e {@code initialize()}
 * retorna imediatamente, sem reconfigurar nada, se essa marca já existir. Como o Spring Test mantém
 * contextos em cache entre dezenas de classes de IT sem nunca os fechar (só fechar dispara {@code
 * markAsUninitialized}), a primeira classe a subir nesta JVM grava essa marca com o encoder dela
 * (texto puro); qualquer contexto único seguinte — como o deste teste, com {@code
 * logging.structured.format.console=ecs} — tem sua reconfiguração de logging <b>pulada</b>, porque
 * a marca já existe, mesmo tendo propriedades diferentes. Resultado observado: o {@code
 * ConsoleAppender} do logger raiz continuava com {@code PatternLayoutEncoder}, nunca com {@code
 * StructuredLogEncoder}. Reproduzido e confirmado por sonda isolada (fora deste módulo, sem Maven):
 * {@code ctx1} (sem properties) nunca fechado seguido de {@code ctx2} (com {@code
 * logging.structured.format.console=ecs}) reproduz exatamente esse encoder incorreto; removendo a
 * marca ({@code LoggerContext.removeObject(LoggingSystem.class.getName())}) antes de {@code ctx2}
 * subir, o encoder correto ({@code StructuredLogEncoder}) é configurado. Por isso o
 * {@code @BeforeAll} remove essa marca antes do contexto deste teste subir — forçando a
 * reconfiguração real do logging com as {@code properties} daqui — e o {@code @AfterAll} remove de
 * novo, para não deixar o formato ECS "vazado" para o próximo contexto que precisar reconfigurar o
 * logging.
 */
@SpringBootTest(
    properties = {
      "logging.structured.format.console=ecs",
      "logging.structured.ecs.service.environment=it-structured"
    })
@AutoConfigureMockMvc
@DirtiesContext
class StructuredLoggingIT extends AbstractPostgresIT {

  private static final String USE_CASE_LOGGER =
      "br.com.itau.people.infrastructure.logging.UseCaseLoggingInterceptor";

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  @BeforeAll
  static void forceLoggingReinitializationForThisContext() {
    resetLoggingSystemInitializedMarker();
  }

  @AfterAll
  static void avoidLeakingTheStructuredFormatToLaterContexts() {
    resetLoggingSystemInitializedMarker();
  }

  private static void resetLoggingSystemInitializedMarker() {
    ((LoggerContext) LoggerFactory.getILoggerFactory()).removeObject(LoggingSystem.class.getName());
  }

  @AfterEach
  void cleanUp() {
    jdbc.sql("delete from departments").update();
  }

  @Test
  void eachLogIsOneJsonLineWithTheStandardFieldsAndTheCorrelationId() throws Exception {
    ILoggingEvent event;
    try (LogCapture logs = LogCapture.of(USE_CASE_LOGGER)) {
      mvc.perform(
              post("/departments")
                  .header("X-Correlation-ID", "json-log-1")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"name\":\"Log Estruturado\",\"costCenterCode\":\"JSN001\"}"))
          .andExpect(status().isCreated());

      event =
          logs.withMessage("usecase.completed").stream()
              .findFirst()
              .orElseThrow(() -> new AssertionError("usecase.completed não foi registrado"));
    }

    Map<String, Object> entry =
        flatten(assertSingleJsonLine(encodeWithTheConfiguredConsoleEncoder(event)));

    assertThat(entry.get("@timestamp")).as("timestamp").isNotNull();
    assertThat(entry.get("log.level")).as("severidade").isEqualTo("INFO");
    assertThat((String) entry.get("log.logger")).as("logger").isEqualTo(USE_CASE_LOGGER);
    assertThat(entry.get("service.name")).as("serviço").isEqualTo("people-management-service");
    assertThat(entry.get("service.environment")).as("ambiente").isEqualTo("it-structured");
    assertThat((String) entry.get("message")).contains("useCase=CreateDepartment");
    assertThat(entry.get("correlationId")).as("correlação do MDC").isEqualTo("json-log-1");
  }

  /**
   * O encoder do {@code ConsoleAppender} do logger raiz: o que o Boot configurou para este
   * contexto.
   */
  private static String encodeWithTheConfiguredConsoleEncoder(ILoggingEvent event) {
    Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    Iterator<Appender<ILoggingEvent>> appenders = root.iteratorForAppenders();
    while (appenders.hasNext()) {
      Appender<ILoggingEvent> appender = appenders.next();
      if (appender instanceof ConsoleAppender<ILoggingEvent> console) {
        Encoder<ILoggingEvent> encoder = console.getEncoder();
        return new String(encoder.encode(event), StandardCharsets.UTF_8).strip();
      }
    }
    throw new AssertionError("nenhum ConsoleAppender encontrado no logger raiz");
  }

  /**
   * Garante o que o nome do teste promete: uma única linha JSON válida (sem quebra de linha
   * embutida), não várias mensagens concatenadas nem uma saída cortada.
   */
  private static String assertSingleJsonLine(String json) {
    assertThat(json).as("uma única linha JSON, sem quebra de linha").doesNotContain("\n", "\r");
    assertThat(json).as("objeto JSON").startsWith("{").endsWith("}");
    return json;
  }

  /**
   * Objeto JSON com chaves aninhadas achatadas ({@code log.logger}). Só desce recursivamente em
   * objetos JSON ({@link Map}); qualquer outro valor (string, número, booleano, nulo, array — por
   * exemplo um {@code error.stack_trace} de várias linhas) é um valor final e entra como está, sem
   * nenhum cast para {@code Map}. Lido como {@link Object} (sem forçar {@code Map.class} no {@code
   * JsonPath}), para que o tipo de cada valor seja o que o parser realmente devolveu.
   */
  private static Map<String, Object> flatten(String json) {
    Map<String, Object> flat = new TreeMap<>();
    flattenValue("", JsonPath.parse(json).read("$"), flat);
    return flat;
  }

  private static void flattenValue(String prefix, Object value, Map<String, Object> out) {
    if (value instanceof Map<?, ?> node) {
      node.forEach((key, nested) -> flattenValue(childPath(prefix, key), nested, out));
    } else {
      out.put(prefix, value);
    }
  }

  private static String childPath(String prefix, Object key) {
    String name = String.valueOf(key);
    return prefix.isEmpty() ? name : prefix + "." + name;
  }
}
