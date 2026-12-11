package br.com.itau.people.architecture.fixtures.organization;

import br.com.itau.people.domain.employee.Employee;

/**
 * Violação controlada usada só por {@code ModuleIsolationRuleProofTest} (GT-3, Fase 5.6): simula
 * uma classe do módulo {@code organization} (pacote termina em {@code .organization}, igual ao
 * padrão {@code ..organization..} da regra) dependendo do módulo {@code employee}. Fica em {@code
 * src/test/java}, fora de {@code Packages.BASE} varrido pelo {@code ModuleIsolationRulesTest} real
 * (que usa {@code ImportOption.DoNotIncludeTests}), então não interfere na regra de produção nem é
 * compilada no artefato final.
 */
class OrganizationModuleIsolationViolationFixture {

  Employee violatesIsolationByReferencingEmployeeModule;
}
