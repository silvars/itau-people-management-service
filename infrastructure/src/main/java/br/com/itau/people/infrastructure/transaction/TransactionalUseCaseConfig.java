package br.com.itau.people.infrastructure.transaction;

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
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Role;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;
import org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.util.ReflectionUtils;

/**
 * Aplica transação aos casos de uso pelo marcador que implementam, sem anotações em application.
 * Mecanismo, política e limitações: ADR-0015.
 *
 * <p>O gerenciador de transação é injetado com {@code @Lazy}: sem isso, criar os advisors (que o
 * auto-proxy creator busca cedo) antecipa DataSource e Flyway e o Spring avisa "not eligible for
 * getting processed by all BeanPostProcessors".
 */
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement(proxyTargetClass = true)
class TransactionalUseCaseConfig {

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  static Advisor commandTransactionAdvisor(@Lazy PlatformTransactionManager transactionManager) {
    return advisor(transactionManager, CommandUseCase.class, false);
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  static Advisor queryTransactionAdvisor(@Lazy PlatformTransactionManager transactionManager) {
    return advisor(transactionManager, QueryUseCase.class, true);
  }

  private static Advisor advisor(
      PlatformTransactionManager transactionManager, Class<?> marker, boolean readOnly) {
    DefaultTransactionAttribute attribute = new DefaultTransactionAttribute();
    attribute.setReadOnly(readOnly);
    MatchAlwaysTransactionAttributeSource source = new MatchAlwaysTransactionAttributeSource();
    source.setTransactionAttribute(attribute);

    ClassFilter implementsMarker = marker::isAssignableFrom;
    StaticMethodMatcher notObjectMethod =
        new StaticMethodMatcher() {
          @Override
          public boolean matches(Method method, Class<?> targetClass) {
            return !ReflectionUtils.isObjectMethod(method);
          }
        };
    ComposablePointcut pointcut =
        new ComposablePointcut(implementsMarker).intersection(notObjectMethod);
    return new DefaultPointcutAdvisor(
        pointcut, new TransactionInterceptor(transactionManager, source));
  }
}
