package br.com.itau.people.infrastructure.logging;

import br.com.itau.people.application.shared.CorrelationId;
import org.slf4j.MDC;

/**
 * Publica um identificador de correlação no MDC durante um trecho de processamento que não nasce de
 * uma requisição HTTP (relay do outbox, consumidor Kafka, consumidor em processo) e restaura o
 * valor anterior ao fechar. Sem isso, as threads reaproveitadas (relay agendado, listener, pool do
 * {@code @Async}) arrastariam o identificador de um trabalho para o próximo.
 *
 * <pre>{@code
 * try (CorrelationScope ignored = CorrelationScope.open(correlationId)) {
 *   ...
 * }
 * }</pre>
 *
 * Um valor ausente ou inválido (política de {@link CorrelationId}) deixa o MDC sem correlação
 * dentro do escopo, em vez de herdar a de outro trabalho.
 */
public final class CorrelationScope implements AutoCloseable {

  private final String previous;

  private CorrelationScope(String previous) {
    this.previous = previous;
  }

  public static CorrelationScope open(String correlationId) {
    String previous = MDC.get(CorrelationId.MDC_KEY);
    if (CorrelationId.isValid(correlationId)) {
      MDC.put(CorrelationId.MDC_KEY, correlationId);
    } else {
      MDC.remove(CorrelationId.MDC_KEY);
    }
    return new CorrelationScope(previous);
  }

  @Override
  public void close() {
    if (previous == null) {
      MDC.remove(CorrelationId.MDC_KEY);
    } else {
      MDC.put(CorrelationId.MDC_KEY, previous);
    }
  }
}
