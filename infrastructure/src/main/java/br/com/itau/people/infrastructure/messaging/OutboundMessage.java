package br.com.itau.people.infrastructure.messaging;

import java.util.UUID;

/**
 * Mensagem pronta para o transporte. {@code body} é o envelope JSON completo (spec §7.2);
 * identificador, tipo e versão repetem campos do envelope para viajarem como metadados do
 * transporte (headers {@code event-id}, {@code event-type}, {@code schema-version}, ADR-0007),
 * permitindo diagnosticar uma mensagem sem abrir o corpo. {@code partitionKey} é o {@code
 * aggregateId}: a ordem por colaborador depende dele.
 */
public record OutboundMessage(
    String partitionKey, UUID eventId, String eventType, int schemaVersion, String body) {}
