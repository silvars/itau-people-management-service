package br.com.itau.people.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.QueryUseCase;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;

/** Convenções de desenho: casos de uso, exceções e portas (R5, R6, R9). */
@AnalyzeClasses(packages = Packages.BASE, importOptions = ImportOption.DoNotIncludeTests.class)
class DesignConventionsRulesTest {

  private static final Set<String> MARKERS =
      Set.of(CommandUseCase.class.getName(), QueryUseCase.class.getName());

  private static final DescribedPredicate<JavaClass> IN_USE_CASE_PACKAGE =
      JavaClass.Predicates.resideInAPackage(Packages.USE_CASES);

  // R5

  @ArchTest
  static final ArchRule useCasesImplementExactlyOneMarker =
      classes()
          .that()
          .resideInAPackage(Packages.USE_CASES)
          .and()
          .areTopLevelClasses()
          .should(implementExactlyOneMarker())
          .because("o marcador decide a transação de escrita ou de leitura (ADR-0015)");

  @ArchTest
  static final ArchRule useCasesAreConcreteAndNotFinal =
      classes()
          .that()
          .resideInAPackage(Packages.USE_CASES)
          .and()
          .areTopLevelClasses()
          .should()
          .notBeInterfaces()
          .andShould()
          .notHaveModifier(JavaModifier.ABSTRACT)
          .andShould()
          .notHaveModifier(JavaModifier.FINAL)
          .because("o proxy transacional (CGLIB) precisa estender a classe (ADR-0015)");

  @ArchTest
  static final ArchRule useCasesDoNotDependOnEachOther =
      classes()
          .that()
          .resideInAPackage(Packages.USE_CASES)
          .should(notDependOnAnotherUseCase())
          .because("composição entre casos de uso esconderia fronteiras transacionais");

  @ArchTest
  static final ArchRule executeDoesNotDeclareCheckedExceptions =
      methods()
          .that()
          .areDeclaredInClassesThat()
          .resideInAPackage(Packages.USE_CASES)
          .and()
          .haveName("execute")
          .should(notDeclareCheckedExceptions())
          .because("exceção verificada não faz rollback por padrão (ADR-0015)");

  // R6

  @ArchTest
  static final ArchRule domainThrowablesAreUnchecked =
      classes()
          .that()
          .resideInAPackage(Packages.DOMAIN)
          .and()
          .areAssignableTo(Throwable.class)
          .should()
          .beAssignableTo(RuntimeException.class)
          .because("exceções não verificadas garantem rollback (ADR-0015)");

  @ArchTest
  static final ArchRule applicationThrowablesAreUnchecked =
      classes()
          .that()
          .resideInAPackage(Packages.APPLICATION)
          .and()
          .areAssignableTo(Throwable.class)
          .should()
          .beAssignableTo(RuntimeException.class)
          .because("exceções não verificadas garantem rollback (ADR-0015)");

  // R9

  @ArchTest
  static final ArchRule repositoryPortsAreInterfaces =
      classes()
          .that()
          .resideInAnyPackage(Packages.DOMAIN, Packages.APPLICATION)
          .and()
          .haveSimpleNameEndingWith("Repository")
          .should()
          .beInterfaces()
          .because(
              "repositório em domain/application é porta; a implementação fica em infrastructure");

  private static ArchCondition<JavaClass> implementExactlyOneMarker() {
    return new ArchCondition<>("implement exactly one of CommandUseCase or QueryUseCase") {
      @Override
      public void check(JavaClass useCase, ConditionEvents events) {
        long markers =
            useCase.getAllRawInterfaces().stream()
                .map(JavaClass::getName)
                .filter(MARKERS::contains)
                .count();
        if (markers != 1) {
          events.add(
              SimpleConditionEvent.violated(
                  useCase, useCase.getName() + " implements " + markers + " use case markers"));
        }
      }
    };
  }

  private static ArchCondition<JavaClass> notDependOnAnotherUseCase() {
    return new ArchCondition<>("not depend on another use case") {
      @Override
      public void check(JavaClass useCase, ConditionEvents events) {
        String self = topLevel(useCase).getName();
        for (Dependency dependency : useCase.getDirectDependenciesFromSelf()) {
          JavaClass target = topLevel(dependency.getTargetClass());
          if (IN_USE_CASE_PACKAGE.test(target) && !target.getName().equals(self)) {
            events.add(SimpleConditionEvent.violated(useCase, dependency.getDescription()));
          }
        }
      }
    };
  }

  private static ArchCondition<JavaMethod> notDeclareCheckedExceptions() {
    return new ArchCondition<>("not declare checked exceptions") {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        for (JavaClass thrown : method.getThrowsClause().getTypes()) {
          boolean checked =
              thrown.isAssignableTo(Throwable.class)
                  && !thrown.isAssignableTo(RuntimeException.class)
                  && !thrown.isAssignableTo(Error.class);
          if (checked) {
            events.add(
                SimpleConditionEvent.violated(
                    method, method.getFullName() + " declares checked " + thrown.getName()));
          }
        }
      }
    };
  }

  private static JavaClass topLevel(JavaClass javaClass) {
    JavaClass current = javaClass;
    while (current.getEnclosingClass().isPresent()) {
      current = current.getEnclosingClass().get();
    }
    return current;
  }
}
