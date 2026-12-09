package br.com.itau.people.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Isolamento entre módulos de negócio (R8). */
@AnalyzeClasses(packages = Packages.BASE, importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleIsolationRulesTest {

  private static final String EMPLOYEE = "..employee..";

  /** VACUOSA hoje: o módulo `employee` não existe, então não há dependência possível a proibir. */
  @ArchTest
  static final ArchRule organizationDoesNotDependOnEmployee =
      noClasses()
          .that()
          .resideInAPackage("..organization..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage(EMPLOYEE)
          .because("organization é o módulo base; employee depende dele, nunca o contrário");

  /**
   * Registra a vacuidade da regra acima. Falha quando o módulo `employee` surgir: nesse momento a
   * regra passa a valer e deve ser provada com uma violação controlada (Fase 4); então este teste
   * é removido.
   */
  @ArchTest
  static void organizationIsolationRuleIsVacuousWhileEmployeeDoesNotExist(JavaClasses classes) {
    assertThat(classes.that(JavaClass.Predicates.resideInAPackage(EMPLOYEE)).stream().toList())
        .as(
            "o módulo employee passou a existir: a regra de isolamento de organization deixou de "
                + "ser vacuosa e precisa de uma violação controlada; remova este teste")
        .isEmpty();
  }
}
