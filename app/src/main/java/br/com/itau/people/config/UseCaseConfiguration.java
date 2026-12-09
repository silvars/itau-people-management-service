package br.com.itau.people.config;

import br.com.itau.people.application.organization.usecase.CreateDepartment;
import br.com.itau.people.application.organization.usecase.CreatePosition;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.domain.organization.DepartmentRegistrationService;
import br.com.itau.people.domain.organization.DepartmentRepository;
import br.com.itau.people.domain.organization.PositionRegistrationService;
import br.com.itau.people.domain.organization.PositionRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Raiz de composição: casos de uso são Java puro e só viram beans aqui. */
@Configuration(proxyBeanMethods = false)
class UseCaseConfiguration {

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }

  @Bean
  IdGenerator idGenerator() {
    return UUID::randomUUID;
  }

  @Bean
  DepartmentRegistrationService departmentRegistrationService(DepartmentRepository departments) {
    return new DepartmentRegistrationService(departments);
  }

  @Bean
  CreateDepartment createDepartment(
      DepartmentRepository departments,
      DepartmentRegistrationService registration,
      IdGenerator ids,
      Clock clock) {
    return new CreateDepartment(departments, registration, ids, clock);
  }

  @Bean
  PositionRegistrationService positionRegistrationService(PositionRepository positions) {
    return new PositionRegistrationService(positions);
  }

  @Bean
  CreatePosition createPosition(
      PositionRepository positions,
      PositionRegistrationService registration,
      IdGenerator ids,
      Clock clock) {
    return new CreatePosition(positions, registration, ids, clock);
  }
}
