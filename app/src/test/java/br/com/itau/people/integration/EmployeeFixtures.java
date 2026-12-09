package br.com.itau.people.integration;

import br.com.itau.people.domain.organization.DepartmentName;
import br.com.itau.people.domain.organization.PositionTitle;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Apoio dos ITs de colaborador: dados sintéticos de departamento e cargo, e limpeza em ordem de FK.
 */
final class EmployeeFixtures {

  private EmployeeFixtures() {}

  static UUID department(JdbcClient jdbc, String name, String costCenterCode) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "insert into departments (id, name, name_key, cost_center_code, created_at) "
                + "values (:id, :name, :key, :code, current_timestamp)")
        .param("id", id)
        .param("name", name)
        .param("key", new DepartmentName(name).key())
        .param("code", costCenterCode)
        .update();
    return id;
  }

  static UUID position(JdbcClient jdbc, String title, String level) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "insert into positions (id, title, title_key, level, created_at) "
                + "values (:id, :title, :key, :level, current_timestamp)")
        .param("id", id)
        .param("title", title)
        .param("key", new PositionTitle(title).key())
        .param("level", level)
        .update();
    return id;
  }

  /**
   * Colaborador referencia departamento e cargo por FK: apagar na ordem inversa. Os ITs de
   * departamento e de cargo também fazem {@code delete from}, então nada pode sobrar daqui. {@code
   * outbox_events} não tem FK para {@code employees}, mas precisa ser limpa aqui também (fatia
   * 4.4): sem isso, linhas de testes anteriores ficariam visíveis para o relay e para asserções de
   * outros testes que rodam contra o mesmo container Postgres estático.
   */
  static void clean(JdbcClient jdbc) {
    jdbc.sql("delete from employee_events").update();
    jdbc.sql("delete from outbox_events").update();
    jdbc.sql("delete from employees").update();
    jdbc.sql("delete from departments").update();
    jdbc.sql("delete from positions").update();
  }
}
