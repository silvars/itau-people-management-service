package br.com.itau.people.domain.shared;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Base de agregados que registram eventos de domínio (padrão collect-and-publish). */
public abstract class AggregateRoot {

  private final List<DomainEvent> events = new ArrayList<>();

  protected void registerEvent(DomainEvent event) {
    events.add(Objects.requireNonNull(event, "event"));
  }

  /** Entrega os eventos acumulados e limpa a coleção: uma segunda chamada devolve vazio. */
  public List<DomainEvent> pullDomainEvents() {
    List<DomainEvent> pulled = List.copyOf(events);
    events.clear();
    return pulled;
  }
}
