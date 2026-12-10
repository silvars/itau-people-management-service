package br.com.itau.people.infrastructure.logging;

import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.QueryUseCase;
import java.lang.reflect.Method;
import org.springframework.aop.Advisor;
import org.springframework.aop.ClassFilter;
import org.springframework.aop.support.ComposablePointcut;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.StaticMethodMatcher;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.core.Ordered;

/**
 * Aplica o log de fronteira a todo caso de uso pelos mesmos marcadores da transação (ADR-0015), sem
 * anotações em application. Roda por fora da transação ({@link Ordered#HIGHEST_PRECEDENCE}): a
 * duração inclui o commit e uma falha no commit também é vista. O proxy é o mesmo que a transação
 * já cria ({@code proxyTargetClass}).
 */
@Configuration(proxyBeanMethods = false)
class UseCaseLoggingConfig {

  private static final String ENTRY_POINT = "execute";

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  static Advisor useCaseLoggingAdvisor() {
    ClassFilter isUseCase =
        type ->
            CommandUseCase.class.isAssignableFrom(type)
                || QueryUseCase.class.isAssignableFrom(type);
    StaticMethodMatcher isExecute =
        new StaticMethodMatcher() {
          @Override
          public boolean matches(Method method, Class<?> targetClass) {
            return ENTRY_POINT.equals(method.getName());
          }
        };
    DefaultPointcutAdvisor advisor =
        new DefaultPointcutAdvisor(
            new ComposablePointcut(isUseCase).intersection(isExecute),
            new UseCaseLoggingInterceptor());
    advisor.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return advisor;
  }
}
