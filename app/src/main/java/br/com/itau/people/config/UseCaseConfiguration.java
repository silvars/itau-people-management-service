package br.com.itau.people.config;

import br.com.itau.people.application.employee.EmployeeHistoryRepository;
import br.com.itau.people.application.employee.EmployeeQueries;
import br.com.itau.people.application.employee.usecase.CreateEmployee;
import br.com.itau.people.application.employee.usecase.DeactivateEmployee;
import br.com.itau.people.application.employee.usecase.ListEmployees;
import br.com.itau.people.application.employee.usecase.RecordEmployeeHistory;
import br.com.itau.people.application.employee.usecase.SearchEmployeesByDepartment;
import br.com.itau.people.application.organization.usecase.CreateDepartment;
import br.com.itau.people.application.organization.usecase.CreatePosition;
import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.domain.employee.EmployeeHiringService;
import br.com.itau.people.domain.employee.EmployeeRepository;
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

  @Bean
  EmployeeHiringService employeeHiringService(
      EmployeeRepository employees,
      DepartmentRepository departments,
      PositionRepository positions) {
    return new EmployeeHiringService(employees, departments, positions);
  }

  @Bean
  CreateEmployee createEmployee(
      EmployeeRepository employees,
      EmployeeHiringService hiring,
      DomainEventPublisher eventPublisher,
      IdGenerator ids,
      Clock clock) {
    return new CreateEmployee(employees, hiring, eventPublisher, ids, clock);
  }

  @Bean
  DeactivateEmployee deactivateEmployee(
      EmployeeRepository employees,
      DomainEventPublisher eventPublisher,
      IdGenerator ids,
      Clock clock) {
    return new DeactivateEmployee(employees, eventPublisher, ids, clock);
  }

  @Bean
  RecordEmployeeHistory recordEmployeeHistory(
      EmployeeHistoryRepository history, IdGenerator ids, Clock clock) {
    return new RecordEmployeeHistory(history, ids, clock);
  }

  @Bean
  ListEmployees listEmployees(EmployeeQueries queries) {
    return new ListEmployees(queries);
  }

  @Bean
  SearchEmployeesByDepartment searchEmployeesByDepartment(EmployeeQueries queries) {
    return new SearchEmployeesByDepartment(queries);
  }
}
