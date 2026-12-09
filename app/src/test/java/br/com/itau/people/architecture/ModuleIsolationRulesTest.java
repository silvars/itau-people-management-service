package br.com.itau.people.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Isolamento entre módulos de negócio (R8). */
@AnalyzeClasses(packages = Packages.BASE, importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleIsolationRulesTest {

  private static final String EMPLOYEE = "..employee..";

  /**
   * Deixou de ser vacuosa na fatia 4.2: o módulo {@code employee} existe e depende de {@code
   * organization} (ids e portas de repositório), então a regra agora barra a seta inversa. A prova
   * com violação controlada (um arquivo temporário em {@code organization} importando {@code
   * employee}, que deve fazer este teste falhar, e depois removido) ainda não foi executada: fica a
   * cargo do autor (nota da sessão da fatia 4.2).
   */
  @ArchTest
  static final ArchRule organizationDoesNotDependOnEmployee =
      noClasses()
          .that()
          .resideInAPackage("..organization..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage(EMPLOYEE)
          .because("organization é o módulo base; employee depende dele, nunca o contrário");
}
