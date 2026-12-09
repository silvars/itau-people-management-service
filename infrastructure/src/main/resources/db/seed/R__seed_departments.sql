-- Dados SINTÉTICOS de demonstração. Carregados somente nos perfis `local` e `docker` (RF-12, ADR-0016).
-- Repetível e idempotente: reexecuta se o arquivo mudar e nunca duplica (SQL portável PostgreSQL/H2).
insert into departments (id, name, name_key, cost_center_code, created_at)
select cast('00000000-0000-4000-8000-000000000001' as uuid), 'Recursos Humanos', 'recursos humanos', 'RH001', current_timestamp
where not exists (select 1 from departments where id = cast('00000000-0000-4000-8000-000000000001' as uuid));

insert into departments (id, name, name_key, cost_center_code, created_at)
select cast('00000000-0000-4000-8000-000000000002' as uuid), 'Tecnologia da Informação', 'tecnologia da informacao', 'TI001', current_timestamp
where not exists (select 1 from departments where id = cast('00000000-0000-4000-8000-000000000002' as uuid));

insert into departments (id, name, name_key, cost_center_code, created_at)
select cast('00000000-0000-4000-8000-000000000003' as uuid), 'Financeiro', 'financeiro', 'FIN001', current_timestamp
where not exists (select 1 from departments where id = cast('00000000-0000-4000-8000-000000000003' as uuid));
