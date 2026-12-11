# Skill `testing-and-verification` — documentação de projeto

> Skill: [`.claude/skills/testing-and-verification/SKILL.md`](../../.claude/skills/testing-and-verification/SKILL.md) · versão **1** · estado: **implementada na branch `feat/phase-3-4-agent-skills` (não mergeada, não revisada pelo autor)**. Fundamentação aprovada em 2026-12-09 ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)). Índice: [README](README.md).

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que **não** prova |
|---|---|---|---|
| **P** | F4 (enforcer mostrava "JDK 21" rodando em 17; achado por **teste negativo**), F5 (aviso de subida que testes verdes não revelaram; achado no **log**), F7 (lacuna achada por relatório de cobertura) em [baseline-findings](../ai-sessions/baseline-findings.md) | Teste verde não basta: log de subida, prova negativa, relatório | F7 tem ressalva de evidência (não reverificável) |
| **P** | G1 da **Fase 2b** (`smoke.sh` quebrava no bash 3.2 do macOS) — **não** é o gate de cobertura G1 | Scripts precisam rodar em `/bin/bash` 3.2 | — |
| **P** | Intervenção 3 ([AI_USAGE §4](../../AI_USAGE.md)): afirmação "sem uso" sem busca de referências | "Sem uso" exige busca | — |
| **P (pós-plano; aceita pelo autor em 2026-12-09, no sentido específico)** | O-21 (lição L11): um gate G1/G2 "passou" porque o `jacoco.exec` acumulava execuções antigas; corrigido com `append=false` | Todo gate novo precisa de violação controlada, com e sem `clean` | É uma falha de **um** gate de cobertura; **não** se generaliza |
| **R** | [ADR-0010](../adr/0010-testing-strategy-and-coverage.md), [ADR-0016](../adr/0016-execution-modes-local-and-compose.md) (`Proposta`) | Fakes em vez de mocks; PostgreSQL real; H2 só em smoke; gates | — |
| **N** | Clean start (EXE-09, [matriz](../engineering/requirements-matrix.md)) | Verificação em máquina limpa é requisito | — |

**Risco declarado:** várias evidências vêm do **mesmo agente** que escreveu o código; a revisão do autor é o contrapeso.

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `testing-and-verification`: escolher o teste certo por camada, rodar os gates certos e **relatar evidência**.
2. **Problema.** Teste que não prova; "pronto" sem rodar; cobertura inflada; aviso de subida ignorado; gate que não falha quando deveria.
3. **Por que existe.** Força o agente a mostrar saída real de comandos (AGENTS.md, regra 3) e a provar salvaguardas.
4. **Por que este recorte.** Definição de pronto + escolha de teste + prova de gate + conferência de log formam um só procedimento de fim de tarefa.
5. **Por que não combinada/dividida.** É **transversal**: cada skill de camada aponta para ela em vez de repetir. Não detalha gates (vivem em `quality-gates.md`/`pom.xml`).
6. **Entradas.** Mudança feita; Java 21 e Docker disponíveis; branch com `origin/main` atualizado.
7. **Procedimento.** Confirmar Java 21; rodar `./mvnw -B clean verify`; conferir log de subida; relatar comando, saída e o que **não** rodou.
8. **Restrições.** Sem baixar limite; sem `-DskipTests` como evidência; sem mock da implementação; sem H2 como prova; sem dado real; sem declarar validação de ferramenta não executada.
9. **Artefatos.** Testes, relato com evidência; violação controlada **temporária** (removida).
10. **Critérios de qualidade.** `verify` verde; G1–G3 e Spotless verdes; subida sem aviso novo; relato com comando e contagem.
11. **Como verificar.** "Validação da v1" e `SKILL.md`.
12. **Relação com outras skills.** Todas; em especial `persistence-and-migrations` (PostgreSQL real) e `secure-data-handling`.
13. **ADRs e padrões.** ADR-0010, ADR-0012, ADR-0016; `docs/engineering/quality-gates.md`.
14. **Evolução.** Limiares por ADR; PIT ganha limiar na Fase 5; novo tipo de teste entra aqui; mensageria exigirá Kafka real (Fase 4).

## Cobertura do §0.6
(1) abertura; (2) "Quando aplicar"; (3) "Relação com outras skills"; (4) "Qual teste, em qual camada" e "Regras" (arquivos reais); (5) "Como validar o uso desta skill"; (6) "Evoluir e manter".

## Validação da v1 (executada em 2026-12-09, Java 21.0.13.1, Copilot; logs em `files/` da sessão, **não versionados**)
| Verificação | Comando | Resultado |
|---|---|---|
| Definição de pronto | `./mvnw -B clean verify` | BUILD SUCCESS (50 s); 24 + 11 + 3 + 46 testes; G1 e G2 "All coverage checks have been met"; Spotless `check` em todos os módulos; **G3 = 99,53% (211/212)**, mínimo 80% |
| Teste negativo do Java (F4) | `./mvnw -B validate` com o Java **padrão da máquina (17.0.20.1)** | BUILD FAILURE: "Este projeto exige Java 21 (LTS). Use `sdk env`…" |
| Log de subida (F5/L8) | jar do `verify`, perfil `local`, porta 18080, Java 21 | `/actuator/health` UP; `POST /departments` 201; **nenhum** `not eligible`/`BeanPostProcessorChecker`/`ERROR`. **4 WARN** presentes: aviso do Flyway sobre H2 2.5.252 ser mais novo que a versão verificada (2.3.2), `LocalModeNotice` (esperado) e 2 avisos do springdoc (esperados, já documentados como G2 da fase 2b). O aviso Flyway/H2 **não tem registro prévio** nos docs (busca por `newer than the version Flyway` sem resultado): **registrado aqui, sem decisão** (autor) |
| Clean start (EXE-09) | `scripts/verify-clean-start.sh "$PWD" --skip-compose` | `CLEAN START OK`: `mvnw -v`, testes unitários, build local, sobe + smoke, aviso "não prova Outbox/Kafka". **Limite:** clonou o estado **commitado** (`cbf38b5`), não o working tree |
| Prova de gate com violação (O-21) | não reexecutada nesta sessão | Evidência **anterior**, de outra sessão: [quality-gates §6](../engineering/quality-gates.md); `append=false` está no `pom.xml` |

**Limites:** não foram executados nesta sessão: modo Compose (`--skip-compose`), PIT do `domain` além do já citado em `domain-modeling`, shellcheck (não instalado). A validação não prova que um agente usando a skill testa melhor; a skill **não foi usada** na construção do repositório.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação: tabela de teste por camada, 10 regras, comandos de pronto e de prova | P: F4, F5, F7, G1 (Fase 2b), Intervenção 3, O-21; R: ADR-0010/0016; N: EXE-09. Sem versão anterior; sem "falha da v1" registrada |
| 1 (rev.) | 2026-12-09 | Bloco "Como validar": removida a expansão incorreta de `PATH` (fica só `export JAVA_HOME=…`) | Auditoria independente (2026-12-09): `export JAVA_HOME=… PATH="$JAVA_HOME/bin:$PATH"` na mesma instrução expande `$JAVA_HOME` **antes** de atribuí-lo (verificado: `PATH` ficou começando por `/bin`); o Maven só precisa de `JAVA_HOME` |
| 2 | 2026-12-10 | Regras 8 (PIT com limiar 90 e job no CI) e 10 (mensageria já provada em Kafka+PostgreSQL reais: ITs nomeados); "Como validar" cita `kit-lint` e os jobs do CI; "Evoluir" sem a promessa de limiar futuro | Revisão A-03 da Fase 5.6 ([skills-review](../evidence/phase-5-6/skills-review.md)): `domain/pom.xml` (`mutationThreshold`), `.github/workflows/ci.yml`, `OutboxRelayIT`, `OutboxToKafkaFlowIT`, `EmployeeEventsConsumerIT`. Falha da v1 = **defasagem** ("hoje não existe", "não existe `kit-lint`") |
