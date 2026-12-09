package br.com.itau.people.interfaces.rest.shared;

import br.com.itau.people.application.organization.CostCenterAlreadyRegisteredException;
import br.com.itau.people.application.organization.DepartmentNameAlreadyRegisteredException;
import br.com.itau.people.application.shared.InvalidRequestException;
import java.net.URI;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.accept.InvalidApiVersionException;
import org.springframework.web.accept.MissingApiVersionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Único advice de erros: toda resposta de erro sai como RFC 9457 com {@code type} e {@code code}
 * (ADR-0009). Não habilitar spring.mvc.problemdetails.enabled: o advice do Boot competiria com este.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  private final String typeBaseUri;
  private final List<String> supportedVersions;

  ApiExceptionHandler(
      @Value("${people.api.problem-type-base-uri}") String typeBaseUri,
      @Value("${spring.mvc.apiversion.supported}") List<String> supportedVersions) {
    this.typeBaseUri = typeBaseUri.endsWith("/") ? typeBaseUri : typeBaseUri + "/";
    this.supportedVersions = supportedVersions;
  }

  @ExceptionHandler(InvalidRequestException.class)
  ProblemDetail invalidRequest(InvalidRequestException e) {
    ProblemDetail problem =
        problem(ProblemCode.VALIDATION_ERROR, "Um ou mais campos são inválidos.");
    problem.setProperty(
        "errors",
        e.errors().stream().map(f -> new FieldProblem(f.field(), f.message())).toList());
    return problem;
  }

  record FieldProblem(String field, String message) {}

  @ExceptionHandler(DepartmentNameAlreadyRegisteredException.class)
  ProblemDetail departmentNameConflict() {
    return problem(
        ProblemCode.DEPARTMENT_NAME_ALREADY_REGISTERED, "Já existe departamento com este nome.");
  }

  @ExceptionHandler(CostCenterAlreadyRegisteredException.class)
  ProblemDetail costCenterConflict() {
    return problem(
        ProblemCode.DEPARTMENT_COST_CENTER_ALREADY_REGISTERED,
        "Já existe departamento com este centro de custo.");
  }

  /** Cobre também NotAcceptableApiVersionException (subclasse). O valor enviado não é ecoado. */
  @ExceptionHandler({InvalidApiVersionException.class, MissingApiVersionException.class})
  ProblemDetail unsupportedVersion() {
    ProblemDetail problem =
        problem(
            ProblemCode.UNSUPPORTED_API_VERSION,
            "A versão solicitada em API-Version não é suportada.");
    problem.setProperty("supportedVersions", supportedVersions);
    return problem;
  }

  @ExceptionHandler(Exception.class)
  ProblemDetail unexpected(Exception e) {
    log.error("Erro inesperado", e);
    return problem(ProblemCode.INTERNAL_ERROR, "Ocorreu um erro inesperado.");
  }

  @Override
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
      HttpMessageNotReadableException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return respond(
        ProblemCode.MALFORMED_REQUEST, "O corpo da requisição não pôde ser lido.", headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return respond(
        ProblemCode.UNSUPPORTED_MEDIA_TYPE, "Use Content-Type: application/json.", headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
      HttpRequestMethodNotSupportedException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return respond(
        ProblemCode.METHOD_NOT_ALLOWED, "Método não permitido para este recurso.", headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleNoResourceFoundException(
      NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    return respond(ProblemCode.RESOURCE_NOT_FOUND, "O recurso solicitado não existe.", headers, request);
  }

  private ResponseEntity<Object> respond(
      ProblemCode code, String detail, HttpHeaders headers, WebRequest request) {
    return handleExceptionInternal(
        new IllegalStateException(code.name()), problem(code, detail), headers, code.status(), request);
  }

  /** Caminho sem query string, para não carregar dados da requisição no erro. */
  private static String currentPath() {
    ServletRequestAttributes attributes =
        (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
    return attributes.getRequest().getRequestURI();
  }

  private ProblemDetail problem(ProblemCode code, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
    problem.setType(URI.create(typeBaseUri + code.slug()));
    problem.setTitle(code.title());
    problem.setProperty("code", code.name());
    problem.setInstance(URI.create(currentPath()));
    return problem;
  }
}
