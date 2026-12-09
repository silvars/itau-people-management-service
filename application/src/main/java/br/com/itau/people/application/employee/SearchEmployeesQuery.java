package br.com.itau.people.application.employee;

/** {@code department} é obrigatório e não pode ser vazio ou em branco. */
public record SearchEmployeesQuery(String department, int page, int size) {}
