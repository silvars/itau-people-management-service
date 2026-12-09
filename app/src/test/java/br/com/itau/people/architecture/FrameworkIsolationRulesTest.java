package br.com.itau.people.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Frameworks e anotações de infraestrutura fora das camadas internas (R1, R2, R7). */
@AnalyzeClasses(packages = Packages.BASE, importOptions = ImportOption.DoNotIncludeTests.class)
class FrameworkIsolationRulesTest {

  private static final String TRANSACTIONAL_SPRING =
      "org.springframework.transaction.annotation.Transactional";
  private static final String TRANSACTIONAL_JAKARTA = "jakarta.transaction.Transactional";
  private static final String ENTITY = "jakarta.persistence.Entity";

  @ArchTest
  static final ArchRule domainIsFrameworkFree =
      noClasses()
          .that()
          .resideInAPackage(Packages.DOMAIN)
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..", "jakarta..", "javax.persistence..", "org.hibernate..")
          .because(
              "o domínio é Java puro (Spring, Jakarta, JPA e Hibernate ficam em infrastructure)");

  @ArchTest
  static final ArchRule applicationIsFrameworkFree =
      noClasses()
          .that()
          .resideInAPackage(Packages.APPLICATION)
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(Packages.SPRING_AND_JAKARTA)
          .because(
              "casos de uso são Java puro; a transação é aplicada pela infraestrutura (ADR-0015)");

  /** ADR-0007: o broker é detalhe de infraestrutura; nem as portas nem as regras o conhecem. */
  @ArchTest
  static final ArchRule domainAndApplicationDoNotKnowKafka =
      noClasses()
          .that()
          .resideInAnyPackage(Packages.DOMAIN, Packages.APPLICATION)
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("org.apache.kafka..", "org.springframework.kafka..")
          .because("Kafka só existe em infrastructure.messaging (ADR-0007)");

  @ArchTest
  static final ArchRule kafkaOnlyInMessagingPackage =
      noClasses()
          .that()
          .resideOutsideOfPackage(Packages.BASE + ".infrastructure.messaging..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("org.apache.kafka..", "org.springframework.kafka..")
          .because(
              "o relay publica pela porta MessagePublisher e não conhece o broker (ADR-0006/0007)");

  @ArchTest
  static final ArchRule transactionalClassesOnlyInInfrastructure =
      noClasses()
          .that()
          .resideOutsideOfPackage(Packages.INFRASTRUCTURE)
          .should()
          .beAnnotatedWith(TRANSACTIONAL_SPRING)
          .orShould()
          .beAnnotatedWith(TRANSACTIONAL_JAKARTA)
          .because("a fronteira transacional é da infraestrutura (ADR-0015)");

  @ArchTest
  static final ArchRule transactionalMethodsOnlyInInfrastructure =
      noMethods()
          .that()
          .areDeclaredInClassesThat()
          .resideOutsideOfPackage(Packages.INFRASTRUCTURE)
          .should()
          .beAnnotatedWith(TRANSACTIONAL_SPRING)
          .orShould()
          .beAnnotatedWith(TRANSACTIONAL_JAKARTA)
          .because("a fronteira transacional é da infraestrutura (ADR-0015)");

  @ArchTest
  static final ArchRule entitiesOnlyInInfrastructure =
      noClasses()
          .that()
          .resideOutsideOfPackage(Packages.INFRASTRUCTURE)
          .should()
          .beAnnotatedWith(ENTITY)
          .because("o modelo de persistência é separado do domínio e vive em infrastructure");
}
