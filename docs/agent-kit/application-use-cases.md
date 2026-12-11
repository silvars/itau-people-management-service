# Skill `application-use-cases` — documentação de projeto

> Skill: [`.claude/skills/application-use-cases/SKILL.md`](../../.claude/skills/application-use-cases/SKILL.md) · versão **1** · estado: **implementada na branch `feat/phase-3-4-agent-skills` (não mergeada, não revisada pelo autor)**. Fundamentação aprovada em 2026-12-09 ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)). Índice: [README](README.md).

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que **não** prova |
|---|---|---|---|
| **R** | [ADR-0015](../adr/0015-transaction-boundary-without-spring-in-application.md), [ADR-0017](../adr/0017-error-translation-by-layer.md) (ambas `Proposta`; a 0015 está **sob revisão pessoal do autor**) | Transação por marcador, sem Spring em `application`; erros por camada | Que as ADRs estejam aceitas |
| **P** | F5 ([baseline-findings](../ai-sessions/baseline-findings.md)): avisos de subida por injeção antecipada, resolvidos com `@Lazy`, vistos no **log**, não nos testes | Teste verde não basta (ver `testing-and-verification`) | — |
| **P** | O-3 ([AI_USAGE §4](../../AI_USAGE.md)): justificativa incorreta na ADR-0015 corrigida **por experimento** | Limitações de transação precisam de verificação executável (L2–L6) | — |

**Divergência (corrigida em 2026-12-09, por pedido expresso do autor, só nos nomes de teste):** a tabela de verificação e o §7 da ADR-0015 citavam `ArchitectureTest.applicationHasNoSpring` e `ArchitectureTest` (classe que nunca existiu); agora citam as regras reais (`FrameworkIsolationRulesTest.applicationIsFrameworkFree` e demais, em 4 classes). O texto da **decisão** da ADR-0015 **não** mudou e segue `Proposta`, sob revisão do autor. **Se o autor revisar a decisão, revisar esta skill.**

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `application-use-cases`: casos de uso Java puros, marcador de transação, comandos/views, portas de aplicação, tradução de erros e testes com fakes.
2. **Problema.** Lógica no controller; `@Transactional` em `application`; caso de uso que conhece JPA/HTTP; caso de uso chamando outro; exceção verificada que comita; erro de domínio virando HTTP.
3. **Por que existe.** Define a fronteira transacional **sem Spring** (ADR-0015), onde cada erro é traduzido (ADR-0017) e como testá-lo.
4. **Por que este recorte.** O que muda junto ao criar um caso de uso: classe + marcador + comando/view + tradução + teste com fake.
5. **Por que não combinada/dividida.** Separada de `domain-modeling` (D-11; reavaliar a fusão só após a Fase 4); não cobre SQL nem DTO HTTP. Publicação de eventos pelo outbox **não** faz parte da v1 (Fase 4).
6. **Entradas.** Requisito (RF/RN), portas existentes, `ErrorCode` e `ProblemCode` existentes.
7. **Procedimento.** Definir comando/view; escolher o marcador; implementar `execute` único; capturar `DomainException` e traduzir; registrar o bean em `config` (módulo `app`); testar com fakes; se houver `ErrorCode` novo, criar o `ProblemCode`.
8. **Restrições.** Sem Spring/Jakarta/JPA/web/Kafka; sem `@Transactional`; não `final`/abstrata; um marcador; sem caso de uso chamando caso de uso; sem tipo de `domain` para `interfaces`; sem exceção verificada.
9. **Artefatos.** Classe de caso de uso, comando, view, mapeamento em `OrganizationErrors`, bean em `UseCaseConfiguration`, testes.
10. **Critérios de qualidade.** G2 verde; ArchUnit verde; `TransactionBoundaryIT` verde; teste do tradutor; `ProblemCodeTest` verde.
11. **Como verificar.** "Validação da v1" e `SKILL.md`.
12. **Relação com outras skills.** `domain-modeling`, `persistence-and-migrations`, `api-contract`, `architecture-boundaries`, `testing-and-verification`.
13. **ADRs e padrões.** ADR-0002, ADR-0010, ADR-0015, ADR-0017; limitações L1–L10 da ADR-0015.
14. **Evolução.** Leitura complexa ⇒ *read-model* por ADR; isolamento/propagação por caso de uso ⇒ ADR (L8); revisão da ADR-0015 pelo autor ⇒ revisar a skill.

## Cobertura do §0.6
(1) problema: abertura do `SKILL.md`; (2) quando aplicar/não: "Quando aplicar"; (3) relação: "Relação com outras skills"; (4) regras e exemplos reais: "Padrões" (`CreateDepartment`, `OrganizationErrors`, `UseCaseConfiguration`…); (5) validar: "Como validar"; (6) evoluir: "Evoluir e manter".

## Validação da v1 (executada em 2026-12-09, Java 21.0.13.1, Copilot; logs em `files/` da sessão, **não versionados**)
| Verificação | Comando | Resultado |
|---|---|---|
| Testes e gate G2 | `./mvnw -B -pl application -am verify` | BUILD SUCCESS; domain 24 + application 11 testes; "All coverage checks have been met" (2×) |
| **Comando sem `-am` (erro encontrado ao validar)** | `./mvnw -B -pl application verify` | **FALHOU**: `Could not find artifact br.com.itau.people:people-domain:jar:0.1.0-SNAPSHOT`. O `SKILL.md` foi **corrigido** para `-am` (mesma lição do `AGENTS.md`) e o comando corrigido passou. Foi o agente quem escreveu o comando errado e a execução real o pegou |
| ArchUnit + ITs de transação | `./mvnw -B -pl app -am test` | BUILD SUCCESS; `DesignConventionsRulesTest` 7, `FrameworkIsolationRulesTest` 5, `TransactionBoundaryIT` 5 (comando comita; `RuntimeException` reverte; exceção verificada comita, limitação L2; query read-only) |
| Nomes de regra e testes citados existem | verificador temporário não versionado ([README do kit §6.1](README.md)) | 0 falhas em 608 tokens |

**Limites:** `readOnly` só foi validado em PostgreSQL (ADR-0015 L9). A validação não mostra que um agente usando a skill escreve melhor casos de uso; a skill **não foi usada** na construção do repositório.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação: padrões de `CreateDepartment`/`OrganizationErrors`/`UseCaseConfiguration`, proibições, validação; comando de validação corrigido para `-am` antes da entrega | R: ADR-0015/0017; P: F5, O-3. Sem versão anterior; sem "falha da v1" registrada |
| 1 (rev.) | 2026-12-09 | Frontmatter: `description` corrigido para YAML válido | Auditoria independente (2026-12-09): o `description` **não era YAML válido** (`: ` em escalar simples; PyYAML 6.0.4: "mapping values are not allowed here"); pela documentação do Claude Code a skill carregaria sem metadados. `:` trocado por `—`; `description` passa a ter 517 caracteres |
| 1 (rev.) | 2026-12-09 | Bloco "Como validar": removida a expansão incorreta de `PATH` (fica só `export JAVA_HOME=…`) | Auditoria independente (2026-12-09): `export JAVA_HOME=… PATH="$JAVA_HOME/bin:$PATH"` na mesma instrução expande `$JAVA_HOME` **antes** de atribuí-lo (verificado: `PATH` ficou começando por `/bin`); o Maven só precisa de `JAVA_HOME` |
| 2 | 2026-12-10 | "Proibido": a frase "evento é Fase 4" virou a regra vigente (evento sai por `DomainEventPublisher`, que grava no Outbox) | Revisão A-03 da Fase 5.6 ([skills-review](../evidence/phase-5-6/skills-review.md)): `application/.../application/shared/DomainEventPublisher.java`, `CreateEmployee.java`, `infrastructure/.../outbox/OutboxDomainEventPublisher.java`. Falha da v1 = **defasagem** |
