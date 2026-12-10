package br.com.itau.people.interfaces.rest.shared;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registra o {@link RequestBodySizeLimitInterceptor} (Fase 5, gap B2) em todas as rotas. */
@Configuration(proxyBeanMethods = false)
class RequestBodySizeLimitConfiguration implements WebMvcConfigurer {

  private final RequestBodySizeLimitInterceptor interceptor;

  RequestBodySizeLimitConfiguration(RequestBodySizeLimitInterceptor interceptor) {
    this.interceptor = interceptor;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(interceptor);
  }
}
