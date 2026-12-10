-- Fatia 4.6 (ADR-0019): identificador de correlação da operação que gerou o evento. É metadado de
-- transporte (vai no header Kafka `correlation-id`), não faz parte do envelope do evento. Nulo para
-- linhas anteriores a esta versão e para eventos criados fora de uma requisição HTTP.
alter table outbox_events add column correlation_id varchar(64);
