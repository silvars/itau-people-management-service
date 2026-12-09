package br.com.itau.people.interfaces.rest.shared;

import java.util.Locale;
import org.springframework.http.HttpStatus;

/**
 * Catálogo de erros da API (spec §8.3). O {@code slug} compõe o campo {@code type} e é imutável.
 */
enum ProblemCode {
  VALIDATION_ERROR(
      HttpStatus.BAD_REQUEST, "Requisição inválida", "Um ou mais campos são inválidos."),
  MALFORMED_REQUEST(
      HttpStatus.BAD_REQUEST,
      "Corpo da requisição malformado",
      "O corpo da requisição não pôde ser lido."),
  UNSUPPORTED_API_VERSION(
      HttpStatus.BAD_REQUEST,
      "Versão de API não suportada",
      "A versão solicitada em API-Version não é suportada."),
  RESOURCE_NOT_FOUND(
      HttpStatus.NOT_FOUND, "Recurso não encontrado", "O recurso solicitado não existe."),
  METHOD_NOT_ALLOWED(
      HttpStatus.METHOD_NOT_ALLOWED,
      "Método não permitido",
      "Método não permitido para este recurso."),
  DEPARTMENT_NAME_ALREADY_REGISTERED(
      HttpStatus.CONFLICT,
      "Nome de departamento já cadastrado",
      "Já existe departamento com este nome."),
  DEPARTMENT_COST_CENTER_ALREADY_REGISTERED(
      HttpStatus.CONFLICT,
      "Centro de custo já cadastrado",
      "Já existe departamento com este centro de custo."),
  POSITION_ALREADY_REGISTERED(
      HttpStatus.CONFLICT,
      "Cargo já cadastrado",
      "Já existe cargo com este título e nível de senioridade."),
  UNSUPPORTED_MEDIA_TYPE(
      HttpStatus.UNSUPPORTED_MEDIA_TYPE,
      "Tipo de mídia não suportado",
      "Use Content-Type: application/json."),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Ocorreu um erro inesperado.");

  private final HttpStatus status;
  private final String title;
  private final String detail;

  ProblemCode(HttpStatus status, String title, String detail) {
    this.status = status;
    this.title = title;
    this.detail = detail;
  }

  HttpStatus status() {
    return status;
  }

  String title() {
    return title;
  }

  String detail() {
    return detail;
  }

  String slug() {
    return name().toLowerCase(Locale.ROOT).replace('_', '-');
  }
}
