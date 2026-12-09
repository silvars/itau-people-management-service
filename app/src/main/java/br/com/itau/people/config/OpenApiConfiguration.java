package br.com.itau.people.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

  @Bean
  OpenAPI openApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("People Management Service")
                .version("v1")
                .description(
                    "Colaboradores, departamentos e cargos. Versionamento por cabeçalho API-Version (padrão 1). "
                        + "Erros em RFC 9457 (application/problem+json)."));
  }
}
