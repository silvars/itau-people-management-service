package br.com.itau.people.interfaces.rest.shared;

import java.util.Locale;
import org.springframework.http.HttpStatus;

/** Catálogo de erros da API (spec §8.3). O {@code slug} compõe o campo {@code type} e é imutável. */
enum ProblemCode {
  VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Requisição inválida"),
  MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Corpo da requisição malformado"),
  UNSUPPORTED_API_VERSION(HttpStatus.BAD_REQUEST, "Versão de API não suportada"),
  RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Recurso não encontrado"),
  METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Método não permitido"),
  DEPARTMENT_NAME_ALREADY_REGISTERED(HttpStatus.CONFLICT, "Nome de departamento já cadastrado"),
  DEPARTMENT_COST_CENTER_ALREADY_REGISTERED(
      HttpStatus.CONFLICT, "Centro de custo já cadastrado"),
  UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de mídia não suportado"),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno");

  private final HttpStatus status;
  private final String title;

  ProblemCode(HttpStatus status, String title) {
    this.status = status;
    this.title = title;
  }

  HttpStatus status() {
    return status;
  }

  String title() {
    return title;
  }

  String slug() {
    return name().toLowerCase(Locale.ROOT).replace('_', '-');
  }
}
