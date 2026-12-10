package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Política de {@code API-Version} (ADR-0009, ADR-0019): cabeçalho ausente → versão padrão; formato
 * inválido ou versão não suportada → 400 {@code UNSUPPORTED_API_VERSION}, sem ecoar o valor; e toda
 * rota de negócio declara uma versão suportada. O caso "2" em {@code POST /departments} já está em
 * {@code DepartmentApiIT}; aqui entram os demais métodos e formatos.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiVersioningIT extends AbstractPostgresIT {

  private static final String TYPE = "https://people-management.example/problems/";

  @Autowired MockMvc mvc;

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  RequestMappingHandlerMapping handlerMapping;

  @Value("${spring.mvc.apiversion.supported}")
  List<String> supportedVersions;

  @Test
  void aMissingHeaderServesTheDefaultVersion() throws Exception {
    mvc.perform(get("/employees")).andExpect(status().isOk());
  }

  @Test
  void theSupportedVersionIsAcceptedExplicitly() throws Exception {
    mvc.perform(get("/employees").header("API-Version", "1")).andExpect(status().isOk());
  }

  /** Inclui formatos que o parser semântico padrão do Spring aceitaria como a versão 1. */
  @ParameterizedTest
  @ValueSource(strings = {"2", "10", "0", "v1", "V1", "01", "-1", "1.0", "1.0.0", "abc", "", " "})
  void anInvalidOrUnsupportedVersionIsRejectedWithoutEchoingIt(String version) throws Exception {
    mvc.perform(get("/employees").header("API-Version", version))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.type").value(TYPE + "unsupported-api-version"))
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_API_VERSION"))
        .andExpect(jsonPath("$.supportedVersions[0]").value("1"))
        .andExpect(jsonPath("$.detail").value(Matchers.not(Matchers.containsString("abc"))))
        .andExpect(jsonPath("$.correlationId").isNotEmpty());
  }

  @Test
  void theSamePolicyAppliesToEveryHttpMethod() throws Exception {
    mvc.perform(
            post("/positions")
                .header("API-Version", "v1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_API_VERSION"));

    mvc.perform(delete("/employees/" + UUID.randomUUID()).header("API-Version", "2"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_API_VERSION"));
  }

  /**
   * Uma rota sem {@code version} responderia a qualquer versão pedida, em silêncio. Ao introduzir
   * uma versão, este teste obriga cada mapeamento a declarar uma versão que o servidor suporta.
   */
  @Test
  void everyBusinessRouteDeclaresASupportedVersion() {
    List<RequestMappingInfo> businessRoutes =
        handlerMapping.getHandlerMethods().entrySet().stream()
            .filter(entry ->
                entry
                    .getValue()
                    .getBeanType()
                    .getPackageName()
                    .startsWith("br.com.itau.people.interfaces"))
            .map(entry -> entry.getKey())
            .toList();

    assertThat(businessRoutes).as("rotas de negócio encontradas").hasSizeGreaterThanOrEqualTo(6);
    assertThat(businessRoutes)
        .allSatisfy(route -> {
          assertThat(route.getVersionCondition()).as("versão declarada em %s", route).isNotNull();
          String declared = route.getVersionCondition().getVersion();
          assertThat(supportedVersions).contains(declared.replaceAll("\\+$", ""));
        });
  }
}
