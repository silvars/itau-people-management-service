package br.com.itau.people.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UnexpectedErrorIT.BoomController.class)
class UnexpectedErrorIT extends AbstractPostgresIT {

  @RestController
  static class BoomController {
    @GetMapping("/test-only/domain-boom")
    String domainBoom() {
      throw new br.com.itau.people.domain.shared.DomainException(
          "regra-de-dominio-sem-mapeamento") {};
    }

    @GetMapping("/test-only/boom")
    String boom() {
      throw new IllegalStateException("detalhe-interno-que-nao-pode-vazar");
    }
  }

  @Autowired MockMvc mvc;

  @Test
  void unexpectedFailureIsAGenericProblemDetailWithoutLeakingInternals() throws Exception {
    mvc.perform(get("/test-only/boom"))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(
            jsonPath("$.type").value("https://people-management.example/problems/internal-error"))
        .andExpect(jsonPath("$.instance").value("/test-only/boom"))
        .andExpect(content().string(Matchers.not(Matchers.containsString("detalhe-interno"))));
  }

  @Test
  void aDomainExceptionThatReachedTheInterfaceIsAnUnexpectedErrorNotABusinessResponse()
      throws Exception {
    mvc.perform(get("/test-only/domain-boom"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(content().string(Matchers.not(Matchers.containsString("regra-de-dominio"))));
  }
}
