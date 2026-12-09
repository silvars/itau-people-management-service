package br.com.itau.people.infrastructure.messaging;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Habilita {@code @Async} só quando o transporte em processo está ativo (perfil {@code inprocess}).
 */
@Configuration(proxyBeanMethods = false)
@Profile("inprocess")
@EnableAsync
class InProcessMessagingConfiguration {}
