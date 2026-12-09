package br.com.itau.people.application.employee;

import br.com.itau.people.application.shared.ApplicationException;

/**
 * Evento que a aplicação não sabe processar (tipo ou versão de esquema desconhecidos). Reentregar
 * não resolve: o adaptador de entrada a classifica como não recuperável e a mensagem vai ao DLT em
 * vez de ser repetida. A mensagem não inclui o conteúdo do evento (RN-11).
 */
public class UnsupportedEventException extends ApplicationException {

  public UnsupportedEventException(String eventType, int schemaVersion) {
    super("Evento não suportado: tipo=" + eventType + " schemaVersion=" + schemaVersion);
  }
}
