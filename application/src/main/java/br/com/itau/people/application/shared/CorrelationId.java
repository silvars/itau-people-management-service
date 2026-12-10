package br.com.itau.people.application.shared;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Política única do identificador de correlação (ADR-0014, ADR-0019): o que é um valor aceitável e
 * como gerar um novo. Fica aqui, em Java puro, para que a entrada HTTP (interfaces) e o transporte
 * de mensagens (infrastructure), que não se conhecem, apliquem exatamente a mesma regra.
 *
 * <p>Não é o {@code eventId}: o {@code eventId} identifica um evento de domínio e é a chave da
 * idempotência; o {@code correlationId} identifica a <i>operação</i> de ponta a ponta e pode
 * atravessar vários eventos.
 */
public final class CorrelationId {

  /** Chave do MDC (e do campo nos logs estruturados). */
  public static final String MDC_KEY = "correlationId";

  /** Tamanho máximo aceito; limita o que um cliente consegue gravar no outbox e nos logs. */
  public static final int MAX_LENGTH = 64;

  /** Letras, dígitos e {@code . _ : -}: cobre UUID e ids de gateways, sem quebra de linha. */
  private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._:-]{1," + MAX_LENGTH + "}");

  private CorrelationId() {}

  public static boolean isValid(String candidate) {
    return candidate != null && VALID.matcher(candidate).matches();
  }

  public static String generate() {
    return UUID.randomUUID().toString();
  }

  /**
   * Reaproveita o valor recebido se for válido; senão gera um novo (nunca rejeita a requisição).
   */
  public static String resolve(String candidate) {
    return isValid(candidate) ? candidate : generate();
  }
}
