package br.com.itau.people.infrastructure.messaging;

import java.time.Duration;

/** Pergunta ao cluster quantos brokers respondem; falha (exceção) se não conseguir perguntar. */
@FunctionalInterface
interface BrokerProbe {

  int liveBrokers(Duration timeout) throws Exception;
}
