package br.com.itau.people.interfaces.rest.shared;

import br.com.itau.people.application.shared.CorrelationId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Entrada do identificador de correlação (ADR-0014, ADR-0019). Aproveita o {@code X-Correlation-ID}
 * válido da requisição ou gera um UUID; publica o valor no MDC durante todo o processamento (logs,
 * erros, outbox) e o devolve no mesmo cabeçalho da resposta — definido <b>antes</b> da cadeia, para
 * existir também em respostas de erro e de rota inexistente. O MDC é sempre limpo no {@code
 * finally}: as threads do servidor são reaproveitadas e um valor esquecido vazaria para outra
 * requisição.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CorrelationIdFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String correlationId = CorrelationId.resolve(request.getHeader(CorrelationHeader.NAME));
    response.setHeader(CorrelationHeader.NAME, correlationId);
    MDC.put(CorrelationId.MDC_KEY, correlationId);
    try {
      chain.doFilter(request, response);
    } finally {
      MDC.remove(CorrelationId.MDC_KEY);
    }
  }
}
