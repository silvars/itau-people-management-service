package br.com.itau.people.infrastructure.outbox;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Só o write-path (inserir {@code PENDING}). O relay não usa este repositório: lê e atualiza por
 * SQL direto (ver {@code OutboxRelay}), porque precisa de {@code SELECT ... FOR UPDATE SKIP
 * LOCKED}.
 */
interface SpringDataOutboxEventRepository extends JpaRepository<OutboxEventJpaEntity, UUID> {}
