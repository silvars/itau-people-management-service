package br.com.itau.people.infrastructure.persistence.organization;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataPositionRepository extends JpaRepository<PositionJpaEntity, UUID> {

  boolean existsByTitleKeyAndLevel(String titleKey, String level);
}
