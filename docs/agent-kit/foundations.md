# Fundamentação das skills v1 — gate da Fase 3.4

> **RASCUNHO para revisão do autor.** Primeiro passo da fatia 3.4 ([phase-3-plan §0.5–0.6](../engineering/phase-3-plan.md)). **Nenhuma skill foi criada e nenhuma será antes de o autor revisar este documento.** Escrito em 2026-12-09 pelo agente (ferramenta e modelo: ver [nota da sessão](../ai-sessions/2026-12-09-phase-3-3-closure-and-3-4-start.md)); a aprovação é do autor. Plano das skills: [agent-kit-plan](../engineering/agent-kit-plan.md).
>
> **Regras deste documento:** cada fundamento é de um tipo — **P** problema real observado · **R** regra arquitetural estabelecida · **N** necessidade verificável — e cita uma evidência **que existe no repositório** (verificada por busca, §6). Nada foi inventado. Onde a evidência é fina, está dito. Fundamentos "pós-plano" nasceram nas fatias 3.1–3.3, depois de o autor ter revisado a tabela do plano, e **precisam de aceite expresso**.

## 1. Fundamentos por skill

Situação de cada linha: **proposta** (nenhuma está aprovada pelo autor).

| # | Skill | Fundamentos (tipo → evidência) | Prova | **Não** prova / risco de especulação | Trava que já existe (T) |
|---|---|---|---|---|---|
| 1 | `architecture-boundaries` | **R** [ADR-0002](../adr/0002-hexagonal-ddd-modular-monolith.md), [ADR-0003](../adr/0003-enforce-boundaries-maven-modules-archunit.md) · **P** F11 ([baseline-findings §A](../ai-sessions/baseline-findings.md)): o Maven não impedia `interfaces → domain` | A direção das dependências precisa de regra explícita; o erro de uma regra automática diz *o que* quebrou, não *onde* o código deveria estar | Só F11 é falha real, e hoje está barrada por teste. A parte "receita de feature vertical" **não tem evidência de uso**: só a Fase 4 a exercita | ArchUnit (PR #9): `layersOnlyDependInward`, `interfacesDoNotDependOnDomain` e demais em `app/src/test/.../architecture/` |
| 2 | `domain-modeling` | **R** ADR-0002, [ADR-0017](../adr/0017-error-translation-by-layer.md) · **P** Intervenção 4 ([AI_USAGE](../../AI_USAGE.md)): o domínio deve lançar o conflito, a aplicação traduz · **P** F12 e [§B.4](../ai-sessions/baseline-findings.md): mutante de `hashCode` aceito, sem teste artificial | Responsabilidade de erro por camada e o critério de não testar o que o contrato não exige | **Evidência fina**: o baseline `Department` é pequeno e não mostrou modelo anêmico. O plano já prevê possível **fusão** com `application-use-cases` após a Fase 4 ([agent-kit-plan §2.2](../engineering/agent-kit-plan.md)) | ArchUnit `domainIsFrameworkFree`, `domainThrowablesAreUnchecked`; G1 (`domain` ≥ 90% / 80%); PIT informativo |
| 3 | `application-use-cases` | **R** [ADR-0015](../adr/0015-transaction-boundary-without-spring-in-application.md), ADR-0017 · **P** F5: avisos de subida por injeção antecipada, resolvidos com `@Lazy` · **P** O-3 ([AI_USAGE §4](../../AI_USAGE.md)): justificativa incorreta na ADR-0015, corrigida por experimento | A transação por marcador tem limitações que só experimento revelou (L2–L6 da ADR-0015) | A ADR-0015 é `Proposta` e o autor a revisa pessoalmente; a skill **não** pode tratá-la como aceita | ArchUnit `DesignConventionsRulesTest` (marcador único, não `final`, sem dependência entre casos de uso, `execute` sem exceção verificada); `TransactionBoundaryIT`; G2 |
| 4 | `persistence-and-migrations` | **R** [ADR-0005](../adr/0005-database-and-migrations.md) · **P** F9 e F10: ajustes de migration e de tipo (`timestamptz`) · **P (pós-plano)** O-20: o check de migrations avaliava a árvore de trabalho e foi corrigido para o índice · **N** divergência H2 × PostgreSQL ([spike §3.1](../engineering/spikes/boot-4.2-spike.md)) · ADR-0015 L6 (`saveAndFlush`) | Migration é imutável e o H2 não prova o PostgreSQL | O-20 é falha do **script**, não de modelagem de persistência; só 1 migration (`V1`) existe | `scripts/check-migrations-immutable.sh` e seu teste (15 casos, no CI); `DepartmentPersistenceIT` (PostgreSQL real); Flyway `validate` |
| 5 | `api-contract` | **R** [ADR-0009](../adr/0009-rest-api-contract-and-versioning.md), ADR-0017 · **P** F6: `instance` ausente, desvio spec × código · **P** O-4: advice do Boot venceu o advice próprio | Contrato de erro (RFC 9457) precisa de teste e de um único *advice* | Só 1 endpoint (`POST /departments`). **Não existe** `docs/api/openapi.json` nem teste de contrato OpenAPI (S11 é da Fase 4): a skill não pode apontar para um comando que ainda não existe | `DepartmentApiIT`, `UnexpectedErrorIT`, `ProblemCodeTest` |
| 6 | `testing-and-verification` | **P** F4, F5, F7 e G1 (achado da Fase 2b sobre bash 3.2, **não** o gate de cobertura G1) em baseline-findings, Intervenção 3 (afirmar "sem uso" sem buscar) · **P (pós-plano)** O-21: gate G1/G2 "passou" com dados antigos do `jacoco.exec` · **R** [ADR-0010](../adr/0010-testing-strategy-and-coverage.md), [ADR-0016](../adr/0016-execution-modes-local-and-compose.md) · **N** clean start (EXE-09, [matriz](../engineering/requirements-matrix.md)) | Teste verde não basta (log de subida, cobertura, prova negativa); H2 não é prova | Várias evidências são do mesmo agente que escreveu o código | G1–G3 e Spotless no `./mvnw verify`; `scripts/verify-clean-start.sh`; PIT informativo (fora do CI) |
| 7 | `secure-data-handling` | **P** O-18: Sonar `yaml:S2068` por senha literal · **P** incidente de autorização ([AI_USAGE §3.1](../../AI_USAGE.md)) · **P (pós-plano)** O-26: regra `allow` com curinga em `.claude/settings.json` · **R** [ADR-0013](../adr/0013-data-handling-and-agent-permissions.md) | Dado sintético, sem segredo literal, permissão de menor privilégio | A parte de **dados** deriva de política (R) com 1 evidência real (O-18); gitleaks e o teste de ausência de PII **não existem**; o efeito de `.claude/settings.json` **não foi validado no Claude Code** | `.claude/settings.json` (só schema validado); Sonar informativo |
| 8 | `agent-kit-maintenance` *(3.5, informativa)* | **N** o kit envelhece ([ADR-0011](../adr/0011-agent-engineering-kit.md), item 7) | Necessidade de revisão verificável | **Sem falha real observada**: fica "derivada de política/necessidade", não "falha" | `kit-lint` (3.5, não existe) |

Todas as linhas atendem ao aceite da 3.4 (≥ 1 evidência rastreável, ou "derivada de política"), **sujeito ao aceite do autor**. O `AGENTS.md` já recolhe as lições L1–L9; skills **não** devem duplicá-lo.

## 2. Evidências pós-plano que precisam de aceite expresso

| Evidência | Origem | Usada em | Observação |
|---|---|---|---|
| O-20 | [AI_USAGE §4](../../AI_USAGE.md), lição L12 | skill 4 | detectada pela revisão do autor (Intervenção 5) |
| O-21 | AI_USAGE §4, lição L11 | skill 6 | detectada pela verificação do agente |
| O-26 | AI_USAGE §4, lição L16 | skill 7 | detectada por análise pedida pelo autor (Intervenção 8) |
| L13, L14, L15, L17 | [clean-code-lessons](../engineering/clean-code-lessons.md) | **não** são de skill de produto: tratam de registro, procedência e níveis de validação | candidatas a `agent-kit-maintenance` ou ao `AGENTS.md` |

## 3. Divergências entre o plano e o repositório (corrigir antes de qualquer skill citá-las)

| Onde | Diz | Realidade verificada | Ação (decisão do autor) |
|---|---|---|---|
| [agent-kit-plan §2.1](../engineering/agent-kit-plan.md) | verificação por `./mvnw -pl app test -Dtest=ArchitectureTest` | a classe `ArchitectureTest` **não existe**; as regras estão em 4 classes (`LayerRulesTest`, `FrameworkIsolationRulesTest`, `DesignConventionsRulesTest`, `ModuleIsolationRulesTest`); o comando correto exige `-am` ([AGENTS.md](../../AGENTS.md)) | a skill 1 deve citar o comando real; corrigir o plano do kit |
| [ADR-0015](../adr/0015-transaction-boundary-without-spring-in-application.md) (tabela de verificação) | `ArchitectureTest.applicationHasNoSpring`, "⏳ pendente" | regra implementada como `FrameworkIsolationRulesTest.applicationIsFrameworkFree` | **a ADR-0015 é revisada pelo autor e está `Proposta`: este rascunho não a altera** |
| agent-kit-plan §2.5 | diff de `docs/api/openapi.json` | o arquivo e o teste de contrato **não existem** | a skill 5 só cita o que existe |

## 4. Decisões que cabem ao autor (gate)

1. Aprova, ajusta ou remove o fundamento de **cada** skill (§1)?
2. Aceita as evidências pós-plano de §2 como fundamento?
3. `domain-modeling`: criar separada de `application-use-cases` (como aprovado em D-11) mesmo com evidência fina, ou adiar a fusão para depois da Fase 4?
4. `api-contract`: criar já, com recorte reduzido (sem OpenAPI), ou esperar a Fase 4?
5. As divergências de §3: corrigir o plano do kit agora? E a ADR-0015 (decisão exclusivamente sua)?
6. Posso iniciar as skills na ordem do plano (1 → 7) assim que aprovar?

## 5. O que fica bloqueado até a aprovação

`.claude/skills/**`, `docs/agent-kit/<skill>.md` (14 itens + CHANGELOG com evidência de origem), `docs/agent-kit/README.md` e qualquer registro de "falha da v1" (que **não** existe: sem registros fictícios, [plano §0.5](../engineering/phase-3-plan.md)). O `kit-lint` e a skill `agent-kit-maintenance` são da 3.5.

## 6. Como as referências foram verificadas

Busca por existência de cada ADR, F#/G#, O-#, Intervenção, L#, arquivo de teste e script citados (resultado na nota da sessão). Isso garante que **existem**, não que as conclusões estejam certas: a revisão do conteúdo é do autor.
