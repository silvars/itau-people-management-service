package br.com.itau.people.application.employee;

import java.util.UUID;

public record CreateEmployeeCommand(
    String name, String email, UUID departmentId, UUID positionId) {}
