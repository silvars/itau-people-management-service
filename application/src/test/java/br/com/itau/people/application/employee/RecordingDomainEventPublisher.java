package br.com.itau.people.application.employee;

import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.domain.shared.DomainEvent;
import java.util.ArrayList;
import java.util.List;

/** Fake em memória da porta (testa comportamento, não interações). */
class RecordingDomainEventPublisher implements DomainEventPublisher {

  final List<DomainEvent> published = new ArrayList<>();

  @Override
  public void publish(DomainEvent event) {
    published.add(event);
  }
}
