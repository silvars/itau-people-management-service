package br.com.itau.people.infrastructure.messaging;

/**
 * A mensagem recebida não é um envelope válido (JSON inválido, campo obrigatório ausente ou com
 * formato errado). Reentregar não conserta: é classificada como não recuperável e vai direto ao
 * DLT, sem consumir as tentativas de nova entrega. Nunca carrega o conteúdo da mensagem.
 */
class MalformedEventException extends RuntimeException {

  MalformedEventException(String message) {
    super(message);
  }

  MalformedEventException(String message, Throwable cause) {
    super(message, cause);
  }
}
