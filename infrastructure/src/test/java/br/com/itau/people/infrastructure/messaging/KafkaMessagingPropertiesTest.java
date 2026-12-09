package br.com.itau.people.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/** Fixa em teste os nomes e padrões do contrato do tópico (ADR-0007, spec §7.3). */
class KafkaMessagingPropertiesTest {

  private static KafkaMessagingProperties bind(Map<String, String> source) {
    return new Binder(new MapConfigurationPropertySource(source))
        .bindOrCreate("people.messaging.kafka", KafkaMessagingProperties.class);
  }

  @Test
  void defaultsMatchTheSpecifiedTopicsRetentionAndRetryPolicy() {
    KafkaMessagingProperties props = bind(Map.of());

    assertThat(props.topic()).isEqualTo("people.employee-events.v1");
    assertThat(props.dltTopic()).isEqualTo("people.employee-events.v1.dlt");
    assertThat(props.partitions()).isEqualTo(3);
    assertThat(props.retention()).isEqualTo(Duration.ofDays(7));
    assertThat(props.dltRetention()).isEqualTo(Duration.ofDays(30));
    assertThat(props.consumer().groupId()).isEqualTo("people-history");
    assertThat(props.consumer().retry().maxRetries()).isEqualTo(4);
  }

  @Test
  void theDeadLetterTopicAlwaysFollowsTheConfiguredTopic() {
    KafkaMessagingProperties props = bind(Map.of("people.messaging.kafka.topic", "outro.topico"));

    assertThat(props.dltTopic()).isEqualTo("outro.topico.dlt");
  }
}
