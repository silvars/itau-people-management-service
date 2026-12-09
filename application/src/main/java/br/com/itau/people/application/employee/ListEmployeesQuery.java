package br.com.itau.people.application.employee;

/** {@code status} é opcional (nulo = sem filtro); valores aceitos: ACTIVE e INACTIVE. */
public record ListEmployeesQuery(String status, int page, int size) {}
