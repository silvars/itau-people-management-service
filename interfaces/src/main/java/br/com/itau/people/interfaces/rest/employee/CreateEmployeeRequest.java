package br.com.itau.people.interfaces.rest.employee;

import java.util.UUID;

/** Sem Bean Validation: as regras do campo vivem uma única vez, no domínio. */
record CreateEmployeeRequest(String name, String email, UUID departmentId, UUID positionId) {}
