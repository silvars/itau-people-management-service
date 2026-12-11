# Skill `architecture-boundaries` — documentação de projeto

> Skill: [`.claude/skills/architecture-boundaries/SKILL.md`](../../.claude/skills/architecture-boundaries/SKILL.md) · versão **1** · estado: **implementada na branch `feat/phase-3-4-agent-skills` (não mergeada, não revisada pelo autor)**. Fundamentação aprovada no gate de 2026-12-09 ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)). Índice do kit: [README](README.md).

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência (existe no repositório) | O que prova | O que **não** prova |
|---|---|---|---|
| **R** | [ADR-0002](../adr/0002-hexagonal-ddd-modular-monolith.md), [ADR-0003](../adr/0003-enforce-boundaries-maven-modules-archunit.md) (ambas `Proposta`) | A direção das dependências é decisão de projeto, imposta por Maven + ArchUnit | Que o desenho é o melhor; só que está decidido |
| **P** | F11 em [baseline-findings](../ai-sessions/baseline-findings.md): o Maven não impedia `interfaces → domain` (`dependency:tree`) | Regra explícita é necessária onde o classpath não impede | F11 é a única falha real e **já está barrada** por teste (PR #9) |

**Ajuste do autor (2026-12-09):** a *receita de feature vertical* **não** faz parte da v1; ver hipótese H-1 abaixo.

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `architecture-boundaries`: ponto de entrada que diz em que módulo/camada um código pertence e como corrigir violação de ArchUnit/enforcer.
2. **Problema que resolve.** Código na camada errada, import proibido, dependência nova sem decisão, tentativa de "consertar" o teste em vez do código. Observado: F11.
3. **Por que existe.** O erro do ArchUnit diz *o que* quebrou, não *onde* o código deveria estar (agent-kit-plan §2.1).
4. **Por que este recorte.** Mapa "onde fica o quê" + catálogo de violações são consultados juntos ao iniciar qualquer tarefa; ambos descrevem a mesma fronteira.
5. **Por que não combinada/dividida.** Dividir em "mapa" e "catálogo" obrigaria carregar duas skills sempre. Não absorve modelagem, SQL nem HTTP: isso pertence às skills irmãs. A receita de feature vertical (prevista na v0.2 do plano) ficou **de fora** por falta de evidência (H-1).
6. **Entradas e contexto.** Descrição da tarefa, `AGENTS.md` (mapa e direção), `docs/spec.md §2`, o teste de arquitetura que falhou.
7. **Procedimento.** (a) Classificar o que se cria pela tabela "onde fica o quê"; (b) se a seta apontar para fora, extrair porta; (c) se um teste falhou, ler `because(...)`, achar a linha no catálogo e corrigir o código; (d) rodar `./mvnw -pl app -am test`.
8. **Restrições e proibições.** Não editar/enfraquecer/suprimir regra; não criar módulo, camada ou dependência sem ADR; não criar abstração sem uso; não tratar as ADRs `Proposta` como aceitas.
9. **Artefatos que pode produzir.** Decisão de onde tocar; movimentação de classes; novas portas. **Não** produz código de negócio sozinha.
10. **Critérios de qualidade.** `./mvnw -pl app -am test` verde; nenhuma regra alterada; dependências Maven inalteradas sem ADR.
11. **Como verificar.** Ver "Validação da v1" abaixo e a seção "Como validar" do `SKILL.md`.
12. **Relação com outras skills.** Roteia para `domain-modeling`, `application-use-cases`, `persistence-and-migrations`, `api-contract`; `testing-and-verification` define "pronto"; `secure-data-handling` é transversal.
13. **ADRs e padrões.** ADR-0002, ADR-0003 (e, por apontamento, ADR-0015/0017 nas regras de convenção). Padrão: hexagonal + DDD em modular monolith.
14. **Como evolui.** Nova regra ArchUnit ⇒ linha no catálogo e violação controlada; mudança de módulos ⇒ ADR + revisão; hipótese H-1 só entra após validada.

## Cobertura do §0.6
| §0.6 | Onde está |
|---|---|
| (1) problema | `SKILL.md` (abertura) e item 2 |
| (2) quando aplicar / não | `SKILL.md` "Quando aplicar" |
| (3) relação com outras skills | `SKILL.md` e item 12 |
| (4) regras e exemplos reais | `SKILL.md` "Onde fica o quê" (arquivos reais) e "Catálogo" |
| (5) como validar | `SKILL.md` "Como validar" e abaixo |
| (6) como evoluir | `SKILL.md` e item 14 |

## Hipótese H-1 (não comprovada) — receita de feature vertical
Registrada em [foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824). **Não** é instrução da skill; validar na Fase 4.

## Validação da v1 (executada em 2026-12-09, Java 21.0.13.1, Copilot; logs em `files/` da sessão, **não versionados**)
| Verificação | Comando | Resultado |
|---|---|---|
| Referências do `SKILL.md` existem (arquivos, regras, ADRs, links) | verificador temporário não versionado ([README do kit §6.1](README.md)) | 0 falhas em 608 tokens; prova negativa registrada no README |
| Regras e comando de baseline | `./mvnw -B -pl app -am test` | BUILD SUCCESS; 24 + 11 + 3 + 46 testes; as 4 classes de arquitetura: 4 + 5 + 7 + 2 |
| Comando por classe do `SKILL.md` | `./mvnw -B -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false` | verde (4 testes) |
| O catálogo prevê a mensagem real | violação controlada: classe em `br.com.itau.people.shared` (pacote não mapeado) e classe em `interfaces` com campo de tipo `domain` | `layersOnlyDependInward` e `interfacesDoNotDependOnDomain` **falharam** com `Class <…TmpViolationA> is not contained in architecture` e `Field <…TmpViolationB.id> has type <…domain…DepartmentId>`, como descrito no catálogo; arquivos **removidos**; mesmo comando voltou a verde, sem resíduo no `git status` |

**Limites:** a validação mostra que o comando e o catálogo correspondem ao comportamento real; **não** mostra que um agente, ao usar a skill, decide melhor (isso é a prova de uso da Fase 4, ainda inexistente). A skill **não foi usada** para construir o repositório.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação (mapa "onde fica o quê" + catálogo de violações + regras + validação) | R: ADR-0002/0003; P: F11. Recorte ajustado pelo autor (receita de feature → H-1). **Não** deriva de falha observada de uma versão anterior (não há versão anterior) |
| 1 (rev.) | 2026-12-09 | Bloco "Como validar": removida a expansão incorreta de `PATH` (fica só `export JAVA_HOME=…`) | Auditoria independente (2026-12-09): `export JAVA_HOME=… PATH="$JAVA_HOME/bin:$PATH"` na mesma instrução expande `$JAVA_HOME` **antes** de atribuí-lo (verificado: `PATH` ficou começando por `/bin`); o Maven só precisa de `JAVA_HOME` |
| 1 (rev.) | 2026-12-09 | "Relação com outras skills": acrescentada a menção a `secure-data-handling` | `kit-lint` (3.5), checagem de simetria de relações: `secure-data-handling` já citava `architecture-boundaries`, mas o inverso não existia e `architecture-boundaries` não está marcada "Transversal" (única exceção documentada, usada por `testing-and-verification`). Achado da 1ª aplicação de `agent-kit-maintenance` ao kit existente; ver [sessão da 3.5](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md) |
| 2 | 2026-12-10 | Catálogo: regras Kafka (`domainAndApplicationDoNotKnowKafka`, `kafkaOnlyInMessagingPackage`) e `useCasesDoNotDependOnEachOther`; linha de Outbox/Kafka em "Onde fica o quê"; `organizationDoesNotDependOnEmployee` deixa de ser "vacuosa por inexistência de `employee`" e passa a registrar a **lacuna** de prova por violação controlada | Revisão A-03 da Fase 5.6 ([skills-review](../evidence/phase-5-6/skills-review.md)): `app/src/test/java/br/com/itau/people/architecture/FrameworkIsolationRulesTest.java`, `DesignConventionsRulesTest.java`, `ModuleIsolationRulesTest.java`; `domain/.../domain/employee/` existe |
| 3 | 2026-12-11 | Catálogo e regra 4: `organizationDoesNotDependOnEmployee` deixa de constar como "lacuna" (agora tem prova); regra 4 aceita o teste com *fixture* como forma de prova | GT-3 da Fase 5.6 ([GT-3 §10](../evidence/phase-5-6/golden-tasks/GT-3/README.md), que previa a frase desatualizada) e `app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRuleProofTest.java` (commit `11205b9`; execução registrada: relatório Surefire local de 2026-12-11 com 1 teste, 0 falhas, produzido pelo `verify` do autor). `kit-lint` **ainda não reexecutado** após esta edição |
