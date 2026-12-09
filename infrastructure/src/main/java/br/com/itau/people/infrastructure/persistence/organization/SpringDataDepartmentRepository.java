package br.com.itau.people.infrastructure.persistence.organization;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataDepartmentRepository extends JpaRepository<DepartmentJpaEntity, UUID> {

  boolean existsByNameKey(String nameKey);

  boolean existsByCostCenterCode(String costCenterCode);
}
