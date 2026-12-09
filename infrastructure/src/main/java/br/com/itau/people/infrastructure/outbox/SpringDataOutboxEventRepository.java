package br.com.itau.people.infrastructure.outbox;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** EXPERIMENTAL (fatia 4.3). Sem consultas de relay (`SELECT ... FOR UPDATE SKIP LOCKED`, 4.4). */
interface SpringDataOutboxEventRepository extends JpaRepository<OutboxEventJpaEntity, UUID> {}
