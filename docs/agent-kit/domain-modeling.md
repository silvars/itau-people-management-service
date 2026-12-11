# Skill `domain-modeling` — documentação de projeto

> Skill: [`.claude/skills/domain-modeling/SKILL.md`](../../.claude/skills/domain-modeling/SKILL.md) · versão **1** · estado: **implementada na branch `feat/phase-3-4-agent-skills` (não mergeada, não revisada pelo autor)**. Fundamentação aprovada em 2026-12-09 ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)). Índice: [README](README.md).

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que **não** prova |
|---|---|---|---|
| **R** | [ADR-0002](../adr/0002-hexagonal-ddd-modular-monolith.md) (itens 3, 4, 6), [ADR-0017](../adr/0017-error-translation-by-layer.md) (`Proposta`) | Entidades ricas, VOs imutáveis, id/relógio injetados, exceções de domínio sem HTTP | — |
| **P** | Intervenção 4 em [AI_USAGE](../../AI_USAGE.md): o domínio deve **lançar** o conflito e a aplicação **traduzir** | Responsabilidade de erro por camada | — |
| **P** | F12 e [baseline-findings §B.4](../ai-sessions/baseline-findings.md): mutante `Department.hashCode → 0` aceito, sem teste artificial | Critério "não testar o que o contrato não exige" | — |

**Evidência fina (declarada):** o baseline `Department` é pequeno e **não** mostrou modelo anêmico; a skill descreve o que o módulo `organization` já faz, não um catálogo de DDD. **Separada de `application-use-cases` por decisão do autor (D-11, reafirmada em 2026-12-09)**; reavaliar a fusão somente após a Fase 4, com evidência de uso conjunto.

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `domain-modeling`: modelar e alterar o módulo `domain` (agregados, VOs, invariantes, serviço de domínio, exceções de negócio, porta de repositório de agregado) e seus testes unitários.
2. **Problema.** Regra de negócio fora do domínio; modelo anêmico; framework, relógio ou UUID globais no domínio; erro de domínio com conhecimento de HTTP.
3. **Por que existe.** O desafio exige DDD "real"; é onde o agente tende a produzir DTOs com getters (agent-kit-plan §2.2). Hoje a prova é o padrão já adotado em `Department`.
4. **Por que este recorte.** Regras de pureza e estilo de teste do domínio (puro, fake de porta) são próprias e consultadas juntas.
5. **Por que não combinada/dividida.** Não funde com `application-use-cases`: pureza e testes diferentes (domínio sem Spring vs. aplicação com fakes de portas) e consumidores diferentes (quem altera só uma invariante não precisa de transação). **Gatilho de fusão:** após a Fase 4, se forem sempre carregadas juntas sem uso isolado. Não inclui eventos de domínio (não existem; Fase 4).
6. **Entradas.** Requisito/regra (`docs/spec.md`, RN-xx), módulo-alvo, código existente em `domain/`.
7. **Procedimento.** Identificar se a regra é de um agregado, de um VO ou da coleção (⇒ serviço de domínio); escrever o teste do comportamento; implementar com id/relógio por parâmetro; lançar exceção de negócio; rodar G1 e ArchUnit.
8. **Restrições.** Sem Spring/Jakarta/JPA/Hibernate; sem setter público; sem `static` de relógio/UUID; exceção não verificada; sem PII em mensagem; não tratar as ADRs `Proposta` como aceitas.
9. **Artefatos.** Classes em `domain/`, testes em `domain/src/test`, fake em memória da porta (teste).
10. **Critérios de qualidade.** G1 (≥ 90% linhas / ≥ 80% ramos) verde; ArchUnit verde; grep de pureza sem saída; teste nomeado pelo comportamento.
11. **Como verificar.** Comandos em "Validação da v1" e no `SKILL.md`.
12. **Relação com outras skills.** `architecture-boundaries` (onde fica), `application-use-cases` (chamador e tradução), `persistence-and-migrations` (mapeamento), `testing-and-verification`.
13. **ADRs e padrões.** ADR-0002, ADR-0010 (fakes, G1, PIT), ADR-0017. Padrões: entidade rica, VO, serviço de domínio.
14. **Evolução.** Padrão novo só na 2ª ocorrência real; fusão a reavaliar após a Fase 4; `Department.restore` a reavaliar na Fase 4 (baseline-findings D.R).

## Cobertura do §0.6
(1) problema: abertura do `SKILL.md`; (2) quando aplicar/não: "Quando aplicar"; (3) relação: "Relação com outras skills"; (4) regras e exemplos reais: "Padrões" (arquivos reais); (5) validar: "Como validar"; (6) evoluir: "Evoluir e manter".

## Validação da v1 (executada em 2026-12-09, Java 21.0.13.1, Copilot; logs em `files/` da sessão, **não versionados**)
| Verificação | Comando | Resultado |
|---|---|---|
| Testes e gate G1 do domínio | `./mvnw -B -pl domain verify` | BUILD SUCCESS; 24 testes; "All coverage checks have been met" |
| PIT sob demanda (domínio) | `./mvnw -B -pl domain org.pitest:pitest-maven:mutationCoverage` | BUILD SUCCESS; 24 mutações, **23 mortas (96%)**, cobertura de linhas das classes mutadas 50/50. Mesma contagem registrada na revisão do baseline (23/24, sobrevivente `Department.hashCode`, F12; [AI_USAGE §7](../../AI_USAGE.md)); **a identidade do sobrevivente desta execução não foi verificada** |
| ArchUnit do domínio | `./mvnw -B -pl app -am test` | BUILD SUCCESS; `FrameworkIsolationRulesTest` 5 e `DesignConventionsRulesTest` 7 verdes |
| Grep de pureza (sem regra ArchUnit equivalente) | `grep -rnE "Instant\.now\|UUID\.randomUUID\|LocalDate(Time)?\.now" domain/src/main` | sem ocorrência (exit 1). **Prova negativa:** com `TmpNow.java` temporário contendo `Instant.now()`, o mesmo grep o detectou (exit 0); arquivo **removido**, grep limpo. Confirmado que **nenhuma** regra em `architecture/` menciona `now()`/`randomUUID` |

**Limites:** o grep de pureza é verificação manual do agente, **não** controle automático (nem CI nem ArchUnit); candidato a regra ArchUnit, **não** implementada aqui (fora do escopo da 3.4). A validação não mostra que um agente usando a skill modela melhor; a skill **não foi usada** na construção do repositório.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação: padrões extraídos de `Department` e VOs, proibições, validação | R: ADR-0002/0017; P: Intervenção 4, F12/§B.4. Sem versão anterior; sem "falha da v1" registrada |
| 1 (rev.) | 2026-12-09 | Bloco "Como validar": removida a expansão incorreta de `PATH` (fica só `export JAVA_HOME=…`) | Auditoria independente (2026-12-09): `export JAVA_HOME=… PATH="$JAVA_HOME/bin:$PATH"` na mesma instrução expande `$JAVA_HOME` **antes** de atribuí-lo (verificado: `PATH` ficou começando por `/bin`); o Maven só precisa de `JAVA_HOME` |
| 1 (rev.) | 2026-12-09 | Linha "Proibido": `Department.restore` reformulada para o que o código e o javadoc sustentam | `Department.restore` deixa de ser "Proibido" como regra própria: o javadoc o reserva a adaptadores de persistência, hoje só um teste o usa; a skill passou a dizer isso (evidência: `grep` de `.restore(`; baseline-findings D.R) |
| 2 | 2026-12-10 | Escopo atualizado: existem `organization` (`Department`, `Position`) e `employee`; comando do PIT passou a `clean test-compile … -DtimestampedReports=false` com `mutationThreshold=90` (também no CI) | Revisão A-03 da Fase 5.6 ([skills-review](../evidence/phase-5-6/skills-review.md)): `domain/src/main/java/.../domain/employee/`, `domain/pom.xml`, `.github/workflows/ci.yml` (job `mutation`), execution-plan Fase 5.3/5.4. Falha da v1 = **defasagem** (texto "só existe `organization`"), não regra errada |
