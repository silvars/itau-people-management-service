package br.com.itau.people.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.EvaluationResult;
import org.junit.jupiter.api.Test;

/**
 * Prova (GT-3, Fase 5.6) de que {@link
 * ModuleIsolationRulesTest#organizationDoesNotDependOnEmployee} realmente barra uma dependência
 * inversa, fechando a lacuna registrada no catálogo da skill {@code architecture-boundaries} e no
 * javadoc daquele teste: a regra existe desde a fatia 4.2, mas nunca tinha sido exercitada contra
 * uma violação controlada, então permanecia vacuosa (regra 4 da skill). O fixture {@link
 * OrganizationModuleIsolationViolationFixture} fica em {@code src/test/java} e é importado aqui
 * manualmente (não pelo {@code @AnalyzeClasses} de produção), por isso não interfere no {@code
 * ModuleIsolationRulesTest} real nem precisa de arquivo temporário removido depois.
 */
class ModuleIsolationRuleProofTest {

  @Test
  void organizationDoesNotDependOnEmployeeRejectsOrganizationFixtureDependingOnEmployee() {
    JavaClasses classesWithControlledViolation =
        new ClassFileImporter()
            .importPackages(
                "br.com.itau.people.architecture.fixtures.organization",
                "br.com.itau.people.domain.employee");

    EvaluationResult result =
        ModuleIsolationRulesTest.organizationDoesNotDependOnEmployee.evaluate(
            classesWithControlledViolation);

    assertThat(result.hasViolation()).isTrue();
    assertThat(result.getFailureReport().getDetails())
        .anySatisfy(
            detail -> assertThat(detail).contains("OrganizationModuleIsolationViolationFixture"));
  }

  @Test
  void theViolationFixtureIsNotPartOfTheProductionClassesTheRealRuleAnalyzes() {
    JavaClasses production =
        new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages(Packages.BASE);

    assertThat(production.stream().map(javaClass -> javaClass.getName()))
        .as("fixture só existe em src/test/java; a regra de produção não pode enxergá-la")
        .noneMatch(name -> name.contains("ViolationFixture"));
    assertThat(
            ModuleIsolationRulesTest.organizationDoesNotDependOnEmployee
                .evaluate(production)
                .hasViolation())
        .as("a regra real segue sem violação nas classes de produção")
        .isFalse();
  }
}
