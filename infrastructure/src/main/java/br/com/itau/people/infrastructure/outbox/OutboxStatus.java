package br.com.itau.people.infrastructure.outbox;

/**
 * Estados de uma linha de outbox (ADR-0006): nasce {@code PENDING}; o relay marca {@code PUBLISHED}
 * após o ack do publicador, ou {@code FAILED} após esgotar as tentativas.
 */
enum OutboxStatus {
  PENDING,
  PUBLISHED,
  FAILED
}
