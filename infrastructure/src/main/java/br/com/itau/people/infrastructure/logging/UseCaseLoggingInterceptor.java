package br.com.itau.people.infrastructure.logging;

import br.com.itau.people.application.shared.ApplicationException;
import br.com.itau.people.application.shared.CommandUseCase;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.support.AopUtils;

/**
 * Logs nos limites dos casos de uso (ADR-0019), em um único lugar e sem tocar {@code application}
 * (que não tem logger). Só o nome do caso de uso, o desfecho e a duração: nunca o comando, a
 * resposta nem a mensagem da exceção, que podem conter dados de pessoas (RN-11).
 *
 * <ul>
 *   <li>{@code usecase.started}: DEBUG.
 *   <li>{@code usecase.completed}: INFO para comandos (alteram estado), DEBUG para consultas.
 *   <li>{@code usecase.rejected}: INFO quando o caso de uso recusa por regra (erro de aplicação:
 *       validação, conflito, não encontrado); nenhuma outra camada registra esses desfechos.
 *   <li>Falha inesperada: <b>não</b> é registrada aqui — quem a trata (advice REST, retry do
 *       consumidor) já a registra com a pilha; registrar de novo duplicaria.
 * </ul>
 */
final class UseCaseLoggingInterceptor implements MethodInterceptor {

  private static final Logger log = LoggerFactory.getLogger(UseCaseLoggingInterceptor.class);

  @Override
  public Object invoke(MethodInvocation invocation) throws Throwable {
    Object target = invocation.getThis();
    String useCase = AopUtils.getTargetClass(target).getSimpleName();
    boolean command = target instanceof CommandUseCase;
    long start = System.nanoTime();
    log.debug("usecase.started useCase={}", useCase);
    try {
      Object result = invocation.proceed();
      if (command) {
        log.info("usecase.completed useCase={} durationMs={}", useCase, millisSince(start));
      } else {
        log.debug("usecase.completed useCase={} durationMs={}", useCase, millisSince(start));
      }
      return result;
    } catch (ApplicationException e) {
      log.info(
          "usecase.rejected useCase={} reason={} durationMs={}",
          useCase,
          e.getClass().getSimpleName(),
          millisSince(start));
      throw e;
    }
  }

  private static long millisSince(long startNanos) {
    return (System.nanoTime() - startNanos) / 1_000_000;
  }
}
