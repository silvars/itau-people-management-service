package br.com.itau.people.domain.shared;

import java.time.Instant;
import java.util.UUID;

/** Fato de negócio ocorrido em um agregado. Identificador e instante são fornecidos de fora. */
public interface DomainEvent {

  UUID eventId();

  Instant occurredAt();
}
