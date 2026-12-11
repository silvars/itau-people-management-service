# Relatório da Fase 0 — Inspeção e planejamento

> **Documento arquivado em 2026-12-11 (histórico, não atualizado).** Relatório da Fase 0 (inspeção e decisões D-01…D-13). Preservado como registro e para rastreabilidade; **não** descreve o estado atual. Estado vigente: `../../AI_USAGE.md` e `../adr/README.md`.


Data: 2026-12-08 · Ferramenta desta sessão: **GitHub Copilot CLI** (sessão local `07d64e3f-8d63-425d-b847-d07c2871166e`; modelo não identificado dentro da sessão).

## 1. Inspeção do repositório

| Verificação | Resultado |
|---|---|
| Branch / commits | `main`, **sem commits** (`git log` falha: "does not have any commits yet") |
| Arquivos antes desta fase | Somente `AGENT_EXECUTION.md` (não rastreado) |
| Código, `pom.xml`, docs, skills, CI | **Inexistentes** |
| Remoto | `silvars/itau-people-management-service`, **público** |
| Ambiente | Java padrão **17** (SDKMAN tem 17, 18, 23, 25; **21 não instalado**), Maven 3.9.9, Docker CLI 29.8.2 com **daemon desligado**, `gh` autenticado |
| Sessões anteriores relacionadas | Nenhuma (outras sessões são de outros repositórios) |

Conclusão: projeto parte do zero; nenhum conflito com artefatos prévios.

## 2. Fontes lidas

- Desafio original (gist) — lido integralmente.
- `AGENT_EXECUTION.md` — lido integralmente (448 linhas).
- Documentação atual consultada em 2026-12-08: Claude Code (skills, memória/`CLAUDE.md`, settings, permissões), GitHub Docs (agent skills), start.spring.io, `spring-boot-dependencies-4.2.0.pom`, `maven-metadata.xml` do Maven Central.

## 3. Divergências, lacunas e achados

| # | Achado | Tratamento |
|---|---|---|
| F-1 | Desafio exige endpoints **sem versão** e valoriza versionamento. | ADR-0009: versionamento nativo por cabeçalho com default v1 (D-03) — **validado no spike**. |
| F-2 | Desafio: "com ou sem container"; baseline fixa PostgreSQL + Kafka. | Perfil `local` (H2 + in-process) somente demonstração — ADR-0005/0007 (D-02, ajustado). |
| F-3 | AGENT_EXECUTION posiciona salvaguardas na Fase 5. | Antecipar o essencial para o fim da Fase 3 (D-04). |
| F-4 | Spring Boot 3.5 já não é oferecido; Boot 4.x é o atual. | ADR-0004: Boot **4.2.0** validado em spike (D-10). |
| F-5 | AGENT_EXECUTION cita `.claude/CLAUDE.md` e Claude Code como agente principal; esta sessão usou Copilot CLI. | Kit portável (`AGENTS.md` + `CLAUDE.md` com `@AGENTS.md`, `.claude/skills` lido pelas duas ferramentas); registrar a ferramenta **real** de cada sessão (D-01). |
| F-6 | Desafio não define semântica de `DELETE`, formato do `department` na busca nem códigos de erro. | Definidos em PRD §5 e spec §8.3 (D-08, ajustado: 404 para colaborador inexistente). |
| F-7 | Desafio pede "documentar o kit" com 4 itens por skill; AGENT_EXECUTION pede 14. | Os 14 itens (superconjunto) em `docs/agent-kit/<skill>.md`. |
| F-8 | Sem `GET` de departamento/cargo, o cliente só conhece IDs pelo `POST`. | RF-11 (Could) (D-07). |
| F-9 | Desafio exige "histórico de commits e PRs preservados"; repositório está sem commits. | Fluxo branch+PR desde o 1º commit (D-13). |
| F-10 | `AGENT_EXECUTION.md` está na raiz, não rastreado. | **Permanece na raiz** (decisão do autor, D-13). |

Nenhum documento prévio contradiz o desafio original (que prevalece, AGENT_EXECUTION §2).

## 4. Riscos principais

Ver PRD §9 e [execution-plan](execution-plan.md). Principais: maturidade de bibliotecas Boot 4.x; Docker desligado; divergência H2×PG; honestidade/consistência do `AI_USAGE.md`; ordem de eventos com múltiplas instâncias.

## 5. Decisões — **aprovadas em 2026-12-08 com ajustes do autor**

Resolução (fonte: respostas do autor à Fase 0; ajustes já incorporados nas ADRs/PRD/SPEC v0.2):

| ID | Resultado | Ajuste do autor | Onde ficou |
|---|---|---|---|
| D-01 | Aprovada | — | ADR-0011; `AI_USAGE.md` §1 |
| D-02 | **Aprovada com ajuste** | H2 só no perfil `local` simplificado; **mensageria em processo não substitui os testes reais de Kafka, Outbox, falhas e idempotência** | ADR-0005, ADR-0006, ADR-0007, spec §7.4/§9/§11 |
| D-03 | **Ajustada** | Manter os caminhos literais do desafio e usar `API-Version` no header (sem fallback `/api/v1`) | ADR-0009, spec §8.2; spike |
| D-04 | Aprovada | — | execution-plan |
| D-05 | Aprovada | — | ai-proof-of-use |
| D-06 | **Revisada** | Evitar dependência Spring espalhada em `application`; alternativa mais simples, sem abstração artificial | **ADR-0015** (marcadores `CommandUseCase`/`QueryUseCase` + advisors na infraestrutura), spike §4 |
| D-07 | Aprovada | — | PRD RF-11 (*Could*) |
| D-08 | **Ajustada** | `DELETE` = inativação lógica; colaborador inexistente → **404** (desafio não exige o contrário); documentar códigos de erro | PRD RN-05/RN-12, spec §8.3 (catálogo) |
| D-09 | Aprovada | — | ADR-0007/0013 |
| D-10 | **Ajustada** | Fazer **spike curto** com Java 21 + Boot 4.2.0 validando dependências críticas **antes** de fixar a versão | [spike](../engineering/spikes/boot-4.2-spike.md) (executado), ADR-0004 |
| D-11 | Aprovada | — | agent-kit-plan |
| D-12 | **Aprovada com ajuste** | Manter 90%, mas **escopo, exclusões e gates separados**; PIT no domínio desejável, **sem** mutation testing da aplicação inteira como bloqueio inicial | ADR-0010 (G1–G3; política do PIT), ADR-0012 |
| D-13 | Aprovada | `AGENT_EXECUTION.md` **permanece na raiz** | execution-plan |

### 5.1 Proposta original (histórico, como apresentada em 2026-12-08)

| ID | Decisão proposta | Recomendação |
|---|---|---|
| D-01 | Ferramenta/modelo do agente nas sessões | Registrar a **real** de cada sessão; kit portável Claude Code + Copilot |
| D-02 | Perfil `local` com H2 + mensageria em processo | Incluir (avaliação sem Docker) |
| D-03 | Versionamento por cabeçalho `API-Version` (default 1), caminhos literais | Aceitar (com fallback `/api/v1`) |
| D-04 | Antecipar guardrails para o fim da Fase 3 | Aceitar |
| D-05 | Baseline da Fase 2 = fatia `Department` + baseline controlado do outbox | Aceitar |
| D-06 | `application` pode usar `@Transactional` (`spring-tx`) | Aceitar |
| D-07 | `GET /departments` e `GET /positions` (Could) | Incluir, baixa prioridade |
| D-08 | `DELETE` = inativação lógica; 422 para referência inexistente; busca por nome | Aceitar |
| D-09 | Eventos sem nome/e-mail | Aceitar |
| D-10 | Spring Boot 4.2.0 (fallback 4.1.3), instalar Java 21 | Aceitar, validar em spike |
| D-11 | 9 skills; `agent-kit-maintenance`; docs em `docs/agent-kit/` | Aceitar |
| D-12 | 90% domínio/aplicação, PIT no domínio, Trivy + dependency-review | Aceitar |
| D-13 | Branch+PR por fase, merge humano, trailers; `AGENT_EXECUTION.md` na raiz ou movido | Aceitar; sem commit/push sem autorização |

## 6. Estado ao fim da consolidação (Fase 1)

- Criados/atualizados apenas **documentos** (PRD, SPEC, 15 ADRs, planos, matriz) e o relatório do spike. O código do spike é descartável e **não** está no repositório.
- Nenhuma skill, workflow, Dockerfile, `pom.xml` ou configuração de agente.
- Nenhum commit/push/PR.
- `AI_USAGE.md` contém **apenas** o que realmente aconteceu.
- Efeitos colaterais no ambiente local (registrados): Temurin 21.0.13.1 instalado via SDKMAN (padrão segue 17); Docker Desktop iniciado; imagens `postgres:17-alpine` e `apache/kafka:4.0.0` baixadas; artefatos Maven no `~/.m2`.
