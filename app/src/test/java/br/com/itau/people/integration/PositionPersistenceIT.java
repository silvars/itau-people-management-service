package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.organization.Position;
import br.com.itau.people.domain.organization.PositionAlreadyRegisteredException;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.organization.PositionRepository;
import br.com.itau.people.domain.organization.PositionTitle;
import br.com.itau.people.domain.organization.SeniorityLevel;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * O contexto sobe com Flyway aplicado e ddl-auto=validate: o schema da migration V2 casa com a
 * entidade {@code PositionJpaEntity}.
 */
@SpringBootTest
class PositionPersistenceIT extends AbstractPostgresIT {

  @Autowired PositionRepository repository;
  @Autowired JdbcClient jdbc;

  @BeforeEach
  void cleanDatabase() {
    jdbc.sql("delete from positions").update();
  }

  private static Position position(String title, SeniorityLevel level) {
    return Position.create(
        new PositionId(UUID.randomUUID()),
        new PositionTitle(title),
        level,
        Instant.now().truncatedTo(ChronoUnit.MICROS));
  }

  @Test
  void flywayAppliedMigrationV2OnAnEmptyDatabase() {
    assertThat(
            jdbc.sql(
                    "select count(*) from flyway_schema_history "
                        + "where script like 'V2__%' and success = true")
                .query(Long.class)
                .single())
        .isEqualTo(1L);
  }

  @Test
  void savesAndFindsByTitleAndLevel() {
    repository.save(position("Gerente de Produto", SeniorityLevel.SENIOR));

    assertThat(
            repository.existsByTitleAndLevel(
                new PositionTitle("GERENTE DE PRODUTO"), SeniorityLevel.SENIOR))
        .isTrue();
    assertThat(repository.existsByTitleAndLevel(new PositionTitle("Outro"), SeniorityLevel.SENIOR))
        .isFalse();
    assertThat(
            repository.existsByTitleAndLevel(
                new PositionTitle("Gerente de Produto"), SeniorityLevel.JUNIOR))
        .isFalse();
  }

  @Test
  void storesTheCreationInstantWithoutLoss() {
    Position position = position("Auditor", SeniorityLevel.PLENO);
    repository.save(position);

    Instant stored =
        jdbc.sql("select created_at from positions where id = :id")
            .param("id", position.id().value())
            .query(java.sql.Timestamp.class)
            .single()
            .toInstant();
    assertThat(stored).isEqualTo(position.createdAt());
  }

  @Test
  void translatesAUniqueTitleAndLevelViolationRaisedByTheDatabase() {
    repository.save(position("Arquiteto de Soluções", SeniorityLevel.SENIOR));

    assertThatThrownBy(
            () -> repository.save(position("ARQUITETO DE SOLUÇÕES", SeniorityLevel.SENIOR)))
        .isInstanceOf(PositionAlreadyRegisteredException.class);
  }

  @Test
  void allowsTheSameTitleAtADifferentLevelInTheRealDatabase() {
    repository.save(position("Engenheiro de Dados", SeniorityLevel.JUNIOR));

    repository.save(position("Engenheiro de Dados", SeniorityLevel.SENIOR));

    assertThat(
            repository.existsByTitleAndLevel(
                new PositionTitle("Engenheiro de Dados"), SeniorityLevel.JUNIOR))
        .isTrue();
    assertThat(
            repository.existsByTitleAndLevel(
                new PositionTitle("Engenheiro de Dados"), SeniorityLevel.SENIOR))
        .isTrue();
  }
}
