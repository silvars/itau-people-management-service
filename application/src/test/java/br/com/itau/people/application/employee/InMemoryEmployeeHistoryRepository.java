package br.com.itau.people.application.employee;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Fake em memória com a mesma semântica do UNIQUE em {@code event_id} do banco. */
class InMemoryEmployeeHistoryRepository implements EmployeeHistoryRepository {

  final List<EmployeeHistoryEntry> entries = new ArrayList<>();
  private final Set<UUID> eventIds = new HashSet<>();

  @Override
  public boolean appendIfAbsent(EmployeeHistoryEntry entry) {
    if (!eventIds.add(entry.eventId())) {
      return false;
    }
    entries.add(entry);
    return true;
  }
}
