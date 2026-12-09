package br.com.itau.people.infrastructure.persistence.employee;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SpringDataEmployeeRepository extends JpaRepository<EmployeeJpaEntity, UUID> {

  boolean existsByEmail(String email);

  Page<EmployeeJpaEntity> findByStatus(String status, Pageable pageable);

  @Query(
      "select e from EmployeeJpaEntity e where e.departmentId in "
          + "(select d.id from DepartmentJpaEntity d where d.nameKey = :nameKey)")
  Page<EmployeeJpaEntity> findByDepartmentNameKey(
      @Param("nameKey") String nameKey, Pageable pageable);
}
