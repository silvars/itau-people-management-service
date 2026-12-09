package br.com.itau.people.infrastructure.outbox;

/**
 * EXPERIMENTAL (fatia 4.3). Estados de uma linha de outbox (ADR-0006): nasce {@code PENDING}; o
 * relay (fatia 4.4, não implementado aqui) marca {@code PUBLISHED} após o ack do broker, ou
 * {@code FAILED} após esgotar as tentativas.
 */
enum OutboxStatus {
  PENDING,
  PUBLISHED,
  FAILED
}
