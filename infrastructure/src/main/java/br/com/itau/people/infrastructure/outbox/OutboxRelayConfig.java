package br.com.itau.people.infrastructure.outbox;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Habilita o processamento de {@code @Scheduled} no contexto (ADR-0006, relay). Inofensivo se
 * nenhum bean {@code @Scheduled} existir — hoje só {@link OutboxRelay}, que é condicional à
 * propriedade {@code people.outbox.relay.enabled}.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class OutboxRelayConfig {}
