package br.com.itau.people.interfaces.rest.shared;

/**
 * Corpo da requisição maior que o limite aceito (Fase 5, gap B2). Lançada pelo {@link
 * RequestBodySizeLimitInterceptor}; mapeada pelo {@link ApiExceptionHandler} para 413, pelo mesmo
 * mecanismo único de erros (nenhum segundo tratador).
 */
final class PayloadTooLargeException extends RuntimeException {}
