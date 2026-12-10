package br.com.itau.people.infrastructure.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.QueryUseCase;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.aop.framework.ProxyFactory;

class UseCaseLoggingInterceptorTest {

  private static final String SECRET = "ana.souza@example.test";

  private Logger logger;
  private Level originalLevel;
  private ListAppender<ILoggingEvent> appender;

  @BeforeEach
  void captureLogs() {
    logger = (Logger) LoggerFactory.getLogger(UseCaseLoggingInterceptor.class);
    originalLevel = logger.getLevel();
    logger.setLevel(Level.INFO);
    appender = new ListAppender<>();
    appender.setContext(logger.getLoggerContext());
    appender.start();
    logger.addAppender(appender);
  }

  @AfterEach
  void restoreLogs() {
    logger.detachAppender(appender);
    logger.setLevel(originalLevel);
  }

  static class StubCommand implements CommandUseCase {
    public String execute(String input) {
      if ("conflict".equals(input)) {
        throw new ConflictException(ErrorCode.EMPLOYEE_EMAIL_ALREADY_REGISTERED);
      }
      if ("boom".equals(input)) {
        throw new IllegalStateException("falha inesperada com " + SECRET);
      }
      return "ok:" + input;
    }
  }

  static class StubQuery implements QueryUseCase {
    public String execute(String input) {
      return "ok:" + input;
    }
  }

  private static <T> T proxyOf(T target) {
    ProxyFactory factory = new ProxyFactory(target);
    factory.setProxyTargetClass(true);
    factory.addAdvice(new UseCaseLoggingInterceptor());
    @SuppressWarnings("unchecked")
    T proxy = (T) factory.getProxy();
    return proxy;
  }

  @Test
  void aCompletedCommandIsLoggedAtInfoWithItsNameAndDurationButNotItsInput() {
    String result = proxyOf(new StubCommand()).execute(SECRET);

    assertThat(result).isEqualTo("ok:" + SECRET);
    assertThat(appender.list).hasSize(1);
    ILoggingEvent event = appender.list.get(0);
    assertThat(event.getLevel()).isEqualTo(Level.INFO);
    assertThat(event.getFormattedMessage())
        .startsWith("usecase.completed useCase=StubCommand durationMs=")
        .doesNotContain(SECRET);
  }

  @Test
  void aCompletedQueryIsNotLoggedAtInfo() {
    proxyOf(new StubQuery()).execute("x");

    assertThat(appender.list).isEmpty();
  }

  @Test
  void aBusinessRejectionIsLoggedAtInfoAndRethrown() {
    StubCommand proxy = proxyOf(new StubCommand());

    assertThatThrownBy(() -> proxy.execute("conflict")).isInstanceOf(ConflictException.class);

    assertThat(appender.list).hasSize(1);
    ILoggingEvent event = appender.list.get(0);
    assertThat(event.getLevel()).isEqualTo(Level.INFO);
    assertThat(event.getFormattedMessage())
        .startsWith("usecase.rejected useCase=StubCommand reason=ConflictException durationMs=");
  }

  @Test
  void anUnexpectedFailureIsRethrownAndLeftToTheEntryPointToLogOnce() {
    StubCommand proxy = proxyOf(new StubCommand());

    assertThatThrownBy(() -> proxy.execute("boom"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining(SECRET);

    assertThat(appender.list).isEmpty();
  }
}
