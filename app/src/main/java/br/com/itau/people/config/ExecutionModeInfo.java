package br.com.itau.people.config;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Publica no {@code /actuator/info} somente o modo de execução (ADR-0016). O contribuinte de
 * ambiente do Spring Boot fica desligado: ele exporia toda propriedade {@code info.*} e toda
 * variável {@code INFO_*} do ambiente.
 */
@Configuration(proxyBeanMethods = false)
class ExecutionModeInfo {

  @Bean
  InfoContributor executionModeInfoContributor(@Value("${info.people.mode}") String mode) {
    return builder -> builder.withDetail("people", Map.of("mode", mode));
  }
}
