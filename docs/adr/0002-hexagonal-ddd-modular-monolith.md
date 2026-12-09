# ADR-0002 — Hexagonal + DDD em modular monolith

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RNF-02, O-3

## Contexto
O desafio exige DDD "real", Clean/Hexagonal, camadas `domain/application/infrastructure/interfaces` e domínio sem frameworks. O sistema vai crescer com novos módulos e integrações. O escopo atual (3 entidades) não justifica microserviços.

## Decisão
1. **Arquitetura hexagonal** com as 4 camadas do desafio; dependências apontam para dentro.
2. **Modular monolith**: módulos de negócio (`organization`, `employee`, `shared`) como pacotes dentro de cada camada, sem ciclos.
3. **Entidades ricas e VOs imutáveis** (`record`) no domínio; sem setters públicos; IDs e relógio injetados (domínio determinístico).
4. **Repositórios (interfaces) vivem em `domain`** (abstração de coleção de agregado, DDD clássico); portas não-agregado vivem em `application`.
5. **Entidades JPA separadas** das de domínio, com mapeadores explícitos em `infrastructure`.
6. **Serviço de domínio apenas quando a regra cruza agregados**: `EmployeeHiringService`.
7. **`application` sem nenhuma dependência de Spring/Jakarta.** A fronteira transacional é aplicada pela infraestrutura sobre marcadores `CommandUseCase`/`QueryUseCase` — ver [ADR-0015](0015-transaction-boundary-without-spring-in-application.md) (que substitui a exceção `@Transactional` originalmente proposta aqui, após revisão do autor).
8. `interfaces` fala só com `application` (comandos/views próprios).

## Alternativas consideradas
- Entidades JPA = entidades de domínio (menos código, mas anotações/proxies no domínio — viola o requisito).
- Portas de repositório em `application` (válido, mas separa a regra "unicidade/existência" do domínio que a usa).
- `@Transactional` em `application` ou `TransactionRunner` como porta: ambas analisadas e rejeitadas na [ADR-0015](0015-transaction-boundary-without-spring-in-application.md).
- Microserviços (rejeitado: AGENT_EXECUTION §3 exige ADR para introduzir).

## Consequências
- (+) Domínio testável sem Spring, regras legíveis, evolução por módulo.
- (−) Mais classes (mapeadores, views); boilerplate aceito em troca de isolamento.
- (−) `employee → organization` é uma dependência direcional entre módulos; se `organization` virar serviço, será preciso trocar o acesso por uma porta/ACL (gatilho de revisão desta ADR).

## Proteção e skills
ADR-0003 (build + ArchUnit). Skills: `architecture-boundaries`, `domain-modeling`, `application-use-cases`.
