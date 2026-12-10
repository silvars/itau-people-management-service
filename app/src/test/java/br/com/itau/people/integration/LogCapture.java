package br.com.itau.people.integration;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.LoggerFactory;

/**
 * Captura os eventos de log (com o MDC de cada um) de um logger, para provar o que foi registrado e
 * com qual correlação — o que a saída de texto do console não mostra de forma estável. Seguro entre
 * threads (relay, listener Kafka e pool assíncrono escrevem em paralelo com o teste). Fechar remove
 * o appender; use em {@code try-with-resources}.
 */
public final class LogCapture implements AutoCloseable {

  private final Logger logger;
  private final CollectingAppender appender = new CollectingAppender();

  private LogCapture(String loggerName) {
    this.logger = (Logger) LoggerFactory.getLogger(loggerName);
    appender.start();
    logger.addAppender(appender);
  }

  /** Tudo o que a aplicação registra (logger raiz, no nível já configurado). */
  public static LogCapture all() {
    return new LogCapture(org.slf4j.Logger.ROOT_LOGGER_NAME);
  }

  public static LogCapture of(Class<?> type) {
    return new LogCapture(type.getName());
  }

  public static LogCapture of(String loggerName) {
    return new LogCapture(loggerName);
  }

  public List<ILoggingEvent> events() {
    return List.copyOf(appender.events);
  }

  /** Eventos cuja mensagem formatada contém o trecho. */
  public List<ILoggingEvent> withMessage(String fragment) {
    return events().stream()
        .filter(event -> event.getFormattedMessage().contains(fragment))
        .toList();
  }

  @Override
  public void close() {
    logger.detachAppender(appender);
    appender.stop();
  }

  private static final class CollectingAppender extends AppenderBase<ILoggingEvent> {

    private final List<ILoggingEvent> events = new CopyOnWriteArrayList<>();

    @Override
    protected void append(ILoggingEvent event) {
      // Materializa o MDC na thread que registrou, antes de ela seguir.
      event.getMDCPropertyMap();
      events.add(event);
    }
  }
}
