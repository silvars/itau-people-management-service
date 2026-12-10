package br.com.itau.people.interfaces.rest.shared;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Limite de tamanho do corpo da requisição (Fase 5, gap B2): nenhum endpoint aceita corpos acima de
 * {@value #MAX_BODY_BYTES} bytes (1 MiB — generoso para os DTOs atuais, cujo maior campo de texto é
 * limitado a 254 caracteres no domínio). Rejeitado pelo {@code Content-Length} declarado, em {@link
 * #preHandle}, antes de o corpo ser lido e desserializado pelo Jackson: uma requisição acima do
 * limite nunca chega ao caso de uso nem grava nada.
 *
 * <p><b>Risco residual, documentado (não coberto por este filtro):</b> um cliente que declare um
 * {@code Content-Length} menor que o real, ou que use {@code Transfer-Encoding: chunked} sem
 * declarar tamanho, não é barrado aqui — exigiria um {@code InputStream} com limite de leitura,
 * fora do escopo desta correção (gap B2 original, Fase 5.1).
 */
@Component
class RequestBodySizeLimitInterceptor implements HandlerInterceptor {

  static final long MAX_BODY_BYTES = 1_048_576L;

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (request.getContentLengthLong() > MAX_BODY_BYTES) {
      throw new PayloadTooLargeException();
    }
    return true;
  }
}
