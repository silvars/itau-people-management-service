package br.com.itau.people.interfaces.rest.organization;

/** Sem Bean Validation: as regras do campo vivem uma única vez, no domínio. */
record CreateDepartmentRequest(String name, String costCenterCode) {}
