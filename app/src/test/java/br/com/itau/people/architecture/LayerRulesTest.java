package br.com.itau.people.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Direção das dependências entre camadas (R3, R4). */
@AnalyzeClasses(packages = Packages.BASE, importOptions = ImportOption.DoNotIncludeTests.class)
class LayerRulesTest {

  /** Bootstrap = classe da raiz + {@code config}: a única camada que enxerga todas as outras. */
  @ArchTest
  static final ArchRule layersOnlyDependInward =
      layeredArchitecture()
          .consideringAllDependencies()
          .layer("Domain")
          .definedBy(Packages.DOMAIN)
          .layer("Application")
          .definedBy(Packages.APPLICATION)
          .layer("Infrastructure")
          .definedBy(Packages.INFRASTRUCTURE)
          .layer("Interfaces")
          .definedBy(Packages.INTERFACES)
          .layer("Bootstrap")
          .definedBy(Packages.BASE, Packages.CONFIG)
          .whereLayer("Bootstrap")
          .mayNotBeAccessedByAnyLayer()
          .whereLayer("Interfaces")
          .mayOnlyBeAccessedByLayers("Bootstrap")
          .whereLayer("Infrastructure")
          .mayOnlyBeAccessedByLayers("Bootstrap")
          .whereLayer("Application")
          .mayOnlyBeAccessedByLayers("Interfaces", "Infrastructure", "Bootstrap")
          .whereLayer("Domain")
          .mayOnlyBeAccessedByLayers("Application", "Infrastructure", "Bootstrap")
          .ensureAllClassesAreContainedInArchitecture();

  @ArchTest
  static final ArchRule interfacesDoNotDependOnDomain =
      noClasses()
          .that()
          .resideInAPackage(Packages.INTERFACES)
          .should()
          .dependOnClassesThat()
          .resideInAPackage(Packages.DOMAIN)
          .because(
              "a camada de interfaces só conhece application; erros chegam traduzidos (ADR-0017)");

  @ArchTest
  static final ArchRule interfacesDoNotDependOnInfrastructure =
      noClasses()
          .that()
          .resideInAPackage(Packages.INTERFACES)
          .should()
          .dependOnClassesThat()
          .resideInAPackage(Packages.INFRASTRUCTURE)
          .because(
              "adaptadores de entrada e de saída não se conhecem; a composição fica em config");

  @ArchTest
  static final ArchRule infrastructureDoesNotDependOnInterfaces =
      noClasses()
          .that()
          .resideInAPackage(Packages.INFRASTRUCTURE)
          .should()
          .dependOnClassesThat()
          .resideInAPackage(Packages.INTERFACES)
          .because(
              "adaptadores de entrada e de saída não se conhecem; a composição fica em config");
}
