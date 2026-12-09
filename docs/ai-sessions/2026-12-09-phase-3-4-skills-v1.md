# Sessão — Gate da 3.4 aprovado e skills v1 (1 → 7)

> **Registro posterior** (2026-12-09, ~08:40 UTC−3), escrito a partir dos comandos executados e dos logs da sessão (em `files/`, **fora do repositório**). **Não há transcrição exportada nem sanitizada.** Relação com as notas anteriores: [encerramento da 3.3 e início da 3.4](2026-12-09-phase-3-3-closure-and-3-4-start.md), [3.3](2026-12-08-phase-3-3-agent-config.md), [3.1–3.3](2026-12-08-phase-3-slices-3-1-to-3-3.md). Auditoria: [audit-traceability-2026-12-08](audit-traceability-2026-12-08.md). Índice do kit: [docs/agent-kit/README.md](../agent-kit/README.md).

## Metadados

| Item | Valor |
|---|---|
| Ferramenta / modelo | Rótulo herdado dos *trailers* ("GitHub Copilot CLI"); a sessão se descreve como assistente usando Copilot SDK no VS Code (**divergência a confirmar pelo autor**). **Modelo não identificado** |
| Sessão | `~/.copilot/session-state/4d485aa3-4714-4bfa-98ab-b777461190a7/` (logs em `files/`, prefixo `3-4-`, fora do repositório) |
| Skills usadas | **Nenhuma.** As skills foram **criadas** nesta sessão e **não** foram usadas para construí-las nem para nada mais |
| Branch / base | `feat/phase-3-4-agent-skills`, HEAD `cbf38b5` (= remota); `main` = `9da76e6`. **Sem commit, sem push, sem PR nesta etapa** (o autor pediu o diff completo antes de qualquer operação Git/GitHub) |
| Instrução do autor (08:24) | Ver §1, citações literais |
| Export | **Não houve** |

## 1. Instrução e decisões do autor (2026-12-09, 08:24; mensagem recebida na sessão)

Citações literais (trechos); o registro completo por decisão está em [foundations §7](../agent-kit/foundations.md#7-decisão-do-autor-2026-12-09-0824).

| # | Autor | O agente fez |
|---|---|---|
| 1 | "Aprovo o gate de fundamentação com os seguintes ajustes e decisões" · "`architecture-boundaries` não deve apresentar a receita de feature vertical como prática comprovada. Retire essa afirmação da v1 ou registre-a como hipótese a validar na Fase 4." | Receita **fora** do `SKILL.md`; registrada só como **H-1** (foundations §7, README do kit §4, plano do kit) |
| 2 | "Aceito O-20, O-21 e O-26 como evidências pós-plano, preservando a natureza específica de cada achado e sem generalizações." | Citadas nos docs das skills 4, 6 e 7 **com a coluna "o que não prova"** |
| 3 | "Mantenha `domain-modeling` e `application-use-cases` separadas, conforme D-11. Reavalie a fusão somente após a Fase 4, com evidência de uso conjunto." | Duas skills; gatilho de reavaliação nos dois docs e no README |
| 4 | "Crie `api-contract` na 3.4 com escopo reduzido ao contrato que existe hoje. Não referencie `docs/api/openapi.json` nem testes OpenAPI como existentes." | Escopo = `POST /departments`, `API-Version`, `ProblemCode`, único advice. `docs/api/openapi.json` só aparece como **inexistente/futuro** |
| 5 | "Corrija `docs/engineering/agent-kit-plan.md` para refletir as classes ArchUnit reais e o comando executável correto. Registre OpenAPI como futuro. **Não altere a ADR-0015**" | Plano corrigido (§2.1, §2.5, cabeçalho e nota datada). **ADR-0015 intocada** |
| 6 | "pode iniciar a criação das skills na ordem 1 → 7, seguindo os critérios do §0.6" · "não autoriza merge, criação de PR ou início da 3.5" · "valide cada skill com evidências reais e apresente o diff completo para revisão antes de qualquer operação Git/GitHub não autorizada" | Skills 1 → 7 criadas e validadas; **nenhuma** operação Git/GitHub de escrita |

## 2. O que foi produzido (todos `.md`; nenhum Java, POM, teste, CI ou ADR)

| Skill | `SKILL.md` (linhas) | Doc de projeto (14 itens + CHANGELOG) | Validação real (resumo; detalhes no doc) |
|---|---|---|---|
| `architecture-boundaries` | 65 | [doc](../agent-kit/architecture-boundaries.md) | `-pl app -am test` verde (4+5+7+2 regras); violação controlada: `layersOnlyDependInward` e `interfacesDoNotDependOnDomain` falharam; removida; verde |
| `domain-modeling` | 45 | [doc](../agent-kit/domain-modeling.md) | `-pl domain verify` (24 testes, G1); PIT 23/24 (96%); grep de pureza com prova negativa |
| `application-use-cases` | 46 | [doc](../agent-kit/application-use-cases.md) | `-pl application -am verify` (G2); ITs de transação; **comando sem `-am` falhou** (O-28) |
| `persistence-and-migrations` | 45 | [doc](../agent-kit/persistence-and-migrations.md) | check de migrations: exit 0 limpo, **exit 1** com `V1` alterada e staged, exit 0 só no disco; 15/15 da suíte; restaurado |
| `api-contract` | 43 | [doc](../agent-kit/api-contract.md) | ITs HTTP verdes; `ErrorCode` sem `ProblemCode` → `ProblemCodeTest` falhou; restaurado |
| `testing-and-verification` | 56 | [doc](../agent-kit/testing-and-verification.md) | `clean verify` BUILD SUCCESS (G3 99,53%); Java 17 reprovado pelo enforcer; subida local sem `not eligible`; clean start OK |
| `secure-data-handling` | 48 | [doc](../agent-kit/secure-data-handling.md) | grep de literais nos dois sentidos; `.gitignore`; schema do `settings.json` 0 erros; gitleaks ausente |

Também: [docs/agent-kit/README.md](../agent-kit/README.md) (índice, como usar, consideradas e não criadas, checklist, validação) e ajustes em [foundations.md](../agent-kit/foundations.md) (§7) e [agent-kit-plan.md](../engineering/agent-kit-plan.md).

## 3. Ocorrências do agente nesta etapa (detectadas pela própria verificação; não são intervenção humana)

- **O-28 — Comando de validação errado no `SKILL.md`.** O agente escreveu `./mvnw -pl application verify`; a execução real falhou (`Could not find artifact …people-domain:jar:0.1.0-SNAPSHOT`) por falta de `-am` (a mesma lição já estava no `AGENTS.md`). Corrigido no `SKILL.md` para `-pl application -am verify` e reexecutado (verde). **Nota:** um comando documentado só vale depois de executado.
- **O-29 — Padrão de grep de segredo com falso positivo.** A 1ª versão acusava `${POSTGRES_PASSWORD:-people}`; achado ao provar o grep nos dois sentidos; padrão corrigido e reprovado (violação detectada, formas permitidas não acusam) antes de entrar no `SKILL.md`.
- **Atalho impreciso `app/config`** (caminho inexistente) nos `SKILL.md` e docs; achado pelo verificador de referências; corrigido para "`config` (módulo `app`)".
- **Processo (sem efeito no repositório):** a 1ª tentativa de subir o jar usou o Java 17 padrão (`UnsupportedClassVersionError`, classe compilada para 21); refeita com o binário do Java 21. Um `export JAVA_HOME=… PATH=$JAVA_HOME/bin:$PATH` numa só linha não atualiza o `PATH` com o novo valor (o shell expande antes de atribuir); o Maven não foi afetado porque lê `JAVA_HOME`.

## 4. Observações **sem decisão** (achadas ao validar; nenhuma corrigida)

| Observação | Evidência | Quem decide |
|---|---|---|
| Aviso do Flyway na subida: H2 2.5.252 mais novo que a versão verificada (2.3.2) | log de subida do perfil `local`; busca nos docs sem registro prévio | autor (registrar ou ignorar) |
| `app.env`/`prod.env` **não** são ignorados pelo `.gitignore` (só `.env` e `.env.*`) | `git check-ignore` | autor |
| Seeds `R__*.sql` **não** são cobertos pelo check de migrations imutáveis (só `V*.sql`) | `scripts/check-migrations-immutable.sh` (regex `/V[0-9]+__`) | autor |
| Pureza do domínio (`Instant.now()`/`UUID.randomUUID()`) **não** tem regra ArchUnit; só um grep manual na skill | nenhuma regra em `architecture/` cita `now()`/`randomUUID` | autor (candidata a regra; ADR-0012) |
| Há `OpenApiConfiguration` (springdoc) e `LocalModeSmokeTest` verifica que o documento é **servido**; isso não é teste de contrato nem snapshot | `config` (módulo `app`), `LocalModeSmokeTest` | informativo (a skill 5 não o usa como verificação) |
| A ADR-0015 (revisão pessoal do autor) ainda cita `ArchitectureTest.applicationHasNoSpring` | [foundations §3](../agent-kit/foundations.md) | autor |
| PIT: 1 mutante sobrevive (23/24), contagem idêntica à da revisão do baseline (sobrevivente `hashCode`, F12); **identidade do sobrevivente de hoje não verificada** | log do PIT; AI_USAGE §7 | autor, se quiser |

## 5. Comandos executados e resultado (Java 21.0.13.1; Copilot)

`./mvnw -B -pl app -am test` (BUILD SUCCESS; 24 + 11 + 3 + 46); `./mvnw -B -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false` (falha com violação; verde depois); `./mvnw -B -pl domain verify`; PIT do `domain`; `./mvnw -B -pl application verify` (**falhou**, O-28) e `-pl application -am verify` (verde); `scripts/check-migrations-immutable.sh`, `scripts/test-check-migrations-immutable.sh` (15/15); `./mvnw -B -pl interfaces -am test -Dtest=ProblemCodeTest …` (falha com violação; verde depois); `./mvnw -B clean verify` (BUILD SUCCESS, 50 s); `./mvnw -B validate` com Java 17 (reprovado, esperado); jar do `verify` em perfil `local` na porta 18080 (health UP, `POST /departments` 201; processo encerrado, porta livre); `scripts/verify-clean-start.sh "$PWD" --skip-compose` (OK; clonou o estado **commitado**); `jsonschema` 4.26.0 em venv temporário (removido) contra o schema do SchemaStore; verificador de referências temporário em `/tmp` (não versionado; 608 tokens, 0 falhas, com prova negativa).

## 6. Limitações

- **Não executados:** modo Compose do clean start; os casos 1–24 do §5.3 de [data-and-permissions](../agent-kit/data-and-permissions.md) no Claude Code (**PENDENTE — validação real no Claude Code**); gitleaks e shellcheck (não instalados).
- **Se o Claude Code carrega as skills** (descoberta em `.claude/skills/`) **não foi verificado**; o formato segue a documentação oficial lida em 2026-12-09.
- A validação prova que **referências e comandos existem e funcionam**, não que um agente produz código melhor com as skills. **Não há prova de uso** (Fase 4).
- Os registros foram escritos pelo próprio agente; a **aprovação do conteúdo é do autor**, que ainda não revisou o diff.
- Sem transcrição exportada; esta nota é reconstrução factual a partir dos comandos e logs.
