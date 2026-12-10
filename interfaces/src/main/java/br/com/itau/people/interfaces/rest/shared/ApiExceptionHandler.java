package br.com.itau.people.interfaces.rest.shared;

import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.CorrelationId;
import br.com.itau.people.application.shared.InvalidParameterException;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.NotFoundException;
import br.com.itau.people.application.shared.ReferenceNotFoundException;
import java.net.URI;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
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
 * Único advice de erros: toda resposta de erro sai como RFC 9457 com {@code type}, {@code code} e
 * {@code correlationId} (ADR-0009, ADR-0019). Não habilitar spring.mvc.problemdetails.enabled: o
 * advice do Boot competiria com este.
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
    ProblemDetail problem = problem(ProblemCode.VALIDATION_ERROR);
    problem.setProperty(
        "errors", e.errors().stream().map(f -> new FieldProblem(f.field(), f.message())).toList());
    return problem;
  }

  record FieldProblem(String field, String message) {}

  /** O código estável da aplicação escolhe o problema; esta classe não conhece tipos de domínio. */
  @ExceptionHandler(ConflictException.class)
  ProblemDetail conflict(ConflictException e) {
    return problem(ProblemCode.valueOf(e.code().name()));
  }

  /** Recurso do caminho inexistente: 404. */
  @ExceptionHandler(NotFoundException.class)
  ProblemDetail notFound(NotFoundException e) {
    return problem(ProblemCode.valueOf(e.code().name()));
  }

  /** Referência inexistente dentro do corpo: 422. */
  @ExceptionHandler(ReferenceNotFoundException.class)
  ProblemDetail referenceNotFound(ReferenceNotFoundException e) {
    return problem(ProblemCode.valueOf(e.code().name()));
  }

  /** O valor recebido não é ecoado: a resposta só informa que há parâmetro inválido. */
  @ExceptionHandler(InvalidParameterException.class)
  ProblemDetail invalidParameter() {
    return problem(ProblemCode.INVALID_PARAMETER);
  }

  /** Cobre também NotAcceptableApiVersionException (subclasse). O valor enviado não é ecoado. */
  @ExceptionHandler({InvalidApiVersionException.class, MissingApiVersionException.class})
  ProblemDetail unsupportedVersion() {
    ProblemDetail problem = problem(ProblemCode.UNSUPPORTED_API_VERSION);
    problem.setProperty("supportedVersions", supportedVersions);
    return problem;
  }

  /** Fase 5, gap B2: corpo acima do limite aceito (interceptor na própria camada HTTP). */
  @ExceptionHandler(PayloadTooLargeException.class)
  ProblemDetail payloadTooLarge() {
    return problem(ProblemCode.PAYLOAD_TOO_LARGE);
  }

  /**
   * Fase 5.2, gap B4 (RN-11): a mensagem de qualquer exceção — e de qualquer causa dela — pode
   * carregar dado pessoal (ex.: o "Detail" que um driver de banco ecoa numa violação de unicidade,
   * se a exceção chegar aqui sem ter sido traduzida por nenhuma camada anterior; o caso típico é um
   * {@code DataIntegrityViolationException} lançado fora de qualquer caso de uso, onde o embrulho
   * de {@code UseCaseLoggingInterceptor} não se aplica). Esta classe não importa tipos de
   * persistência (ADR-0017) e não decide por tipo: suprime a mensagem de **qualquer** exceção
   * inesperada, sempre, mantendo só o que é seguro para diagnóstico — classe original (no texto do
   * log), pilha de frames (local do código, nunca dado de usuário) e {@code correlationId} (MDC).
   */
  @ExceptionHandler(Exception.class)
  ProblemDetail unexpected(Exception e) {
    log.error("Erro inesperado; classe original: {}", e.getClass().getName(), withoutMessage(e));
    return problem(ProblemCode.INTERNAL_ERROR);
  }

  /** Mesma pilha (local do código), sem mensagem nem causa — a mensagem é o único vetor de PII. */
  private static Throwable withoutMessage(Throwable original) {
    Throwable safe = new Throwable("mensagem suprimida (RN-11)");
    safe.setStackTrace(original.getStackTrace());
    return safe;
  }

  @Override
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
      HttpMessageNotReadableException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return respond(ProblemCode.MALFORMED_REQUEST, headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleTypeMismatch(
      TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    return respond(ProblemCode.INVALID_PARAMETER, headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return respond(ProblemCode.UNSUPPORTED_MEDIA_TYPE, headers, request);
  }

  /** Fase 5, gap B1: nenhum tipo de mídia aceitável pôde ser produzido (ex.: {@code Accept}). */
  @Override
  protected ResponseEntity<Object> handleHttpMediaTypeNotAcceptable(
      HttpMediaTypeNotAcceptableException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return respond(ProblemCode.NOT_ACCEPTABLE, headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
      HttpRequestMethodNotSupportedException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return respond(ProblemCode.METHOD_NOT_ALLOWED, headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleNoResourceFoundException(
      NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    return respond(ProblemCode.RESOURCE_NOT_FOUND, headers, request);
  }

  /**
   * Passagem comum das respostas de erro geradas pelo {@link ResponseEntityExceptionHandler}: até
   * as que este advice não mapeia por código (exceções do Spring MVC sem tratador próprio) saem com
   * o identificador de correlação.
   */
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex,
      Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request) {
    if (body instanceof ProblemDetail problem) {
      addCorrelationId(problem);
    }
    return super.handleExceptionInternal(ex, body, headers, statusCode, request);
  }

  private ResponseEntity<Object> respond(
      ProblemCode code, HttpHeaders headers, WebRequest request) {
    return handleExceptionInternal(
        new IllegalStateException(code.name()), problem(code), headers, code.status(), request);
  }

  private static void addCorrelationId(ProblemDetail problem) {
    String correlationId = MDC.get(CorrelationId.MDC_KEY);
    if (correlationId != null) {
      problem.setProperty("correlationId", correlationId);
    }
  }

  /** Caminho sem query string, para não carregar dados da requisição no erro. */
  private static String currentPath() {
    ServletRequestAttributes attributes =
        (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
    return attributes.getRequest().getRequestURI();
  }

  private ProblemDetail problem(ProblemCode code) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), code.detail());
    problem.setType(URI.create(typeBaseUri + code.slug()));
    problem.setTitle(code.title());
    problem.setProperty("code", code.name());
    problem.setInstance(URI.create(currentPath()));
    addCorrelationId(problem);
    return problem;
  }
}
