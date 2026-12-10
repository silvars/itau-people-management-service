package br.com.itau.people.interfaces.rest.shared;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.accept.ApiVersionParser;

/**
 * Registra o parser estrito de {@code API-Version}. A origem do cabeçalho, a versão padrão e as
 * versões suportadas continuam em {@code spring.mvc.apiversion.*} (application.yml); o Spring Boot
 * usa qualquer bean {@link ApiVersionParser} ao configurar o versionamento.
 */
@Configuration(proxyBeanMethods = false)
class ApiVersioningConfiguration {

  @Bean
  ApiVersionParser<Integer> apiVersionParser() {
    return new MajorApiVersionParser();
  }
}
