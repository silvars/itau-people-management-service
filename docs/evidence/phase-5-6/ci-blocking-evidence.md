# B-02 — Evidência de CI bloqueante (e B-04 parcial)

> Levantamento **só de leitura** (`gh api`, `gh run`, `gh pr`) em 2026-12-10/11. Nada foi alterado no GitHub por mim. **Estado atualizado em 2026-12-11: B-02 PARCIAL** — o ruleset `main-protect` **agora exige** 5 checks (§6), mas o **bloqueio efetivo do merge não foi demonstrado** (falta a PR descartável com check vermelho) e `dependency-review` não é obrigatório. As §1–§5 abaixo descrevem o estado **no momento do levantamento original** (antes do ruleset com checks) e são mantidas como histórico; a §6 é a fonte vigente.

## 1. Quatro níveis que não se confundem

| Nível | Pergunta | Resposta | Evidência |
|---|---|---|---|
| **Configurado** | O workflow existe no repositório? | **Sim** | `.github/workflows/ci.yml` (jobs `build-test`, `quality`, `mutation`, `clean-start`, `security`), `.github/workflows/dependency-review.yml` (job `dependency-review`) |
| **Executado** | Rodou no GitHub Actions? | **Sim** | `main@3e164a7`: [run 48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492) (todos os jobs `success`); PR #24: [48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851) (CI) e [48681702897](https://github.com/silvars/itau-people-management-service/actions/runs/48681702897) (Dependency Review); `main@3f84798`: [run 48688854209](https://github.com/silvars/itau-people-management-service/actions/runs/48688854209) concluído `success` (consultado em 2026-12-11) |
| **Aprovado** | Os checks passaram? | **Sim** nos commits acima; **não** no head da PR #25 (`mutation` falhou, ver §2) | `gh api repos/…/commits/3e164a7/check-runs`; `gh pr view 25 --json statusCheckRollup` |
| **Exigido para merge** | O GitHub impede o merge se um check falhar? | **NÃO** | `gh api repos/silvars/itau-people-management-service/branches/main/protection` → HTTP 404 "Branch not protected"; `gh api repos/…/rulesets` → `[]` |

## 2. Prova empírica de que os checks não são bloqueantes para merge

- **[F]** A PR #25 (Dependabot, `maven-minor-patch`) foi **mergeada por `silvars` em 2026-12-11T01:17:04Z (merge `3f84798`) com o check `mutation` em `FAILURE`** no head `f3c51c7` ([run 48685647999](https://github.com/silvars/itau-people-management-service/actions/runs/48685647999)). Os demais checks (`build-test`, `quality`, `clean-start`, `security`, `dependency-review`, SonarCloud) estavam `SUCCESS`.
- **[F]** A causa do `mutation` vermelho foi de infraestrutura, não de código: `wget: Failed to fetch https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.10.3-bin.zip` (download do Maven Wrapper). Não houve reexecução registrada daquele run antes do merge (a lista de runs da branch tem só um run de CI, `failure`).
- **[I]** Sem branch protection, o merge com check vermelho é possível — exatamente o que a lista acima mostra. O mesmo vale para o autor ou para qualquer pessoa com permissão de escrita.
- **[F]** Em sentido contrário, há evidência de que o CI **detecta** violações: na PR #24, o run `7dbb5f7` ([48677624093](https://github.com/silvars/itau-people-management-service/actions/runs/48677624093)) falhou no passo "Trivy image — vulnerabilidades" (CVEs HIGH com correção) e o run `b14b064` ([48680979159](https://github.com/silvars/itau-people-management-service/actions/runs/48680979159)) falhou em "Trivy FS — segredos e misconfiguration"; ambos foram corrigidos e o CI passou em `d9e58af`. Detectar ≠ impedir o merge.

## 3. Artefatos publicados (por workflow, conforme `ci.yml`)

| Artefato | Job | Observação |
|---|---|---|
| `jacoco-reports` | `build-test` | `if: always()` |
| `pit-reports` | `mutation` | `domain/target/pit-reports/`; score 97,67% (126/129) no run 48681702851 segundo `execution-plan.md` |
| `gitleaks-report`, `trivy-fs-reports`, `trivy-image-report` | `security` | JSON; Trivy FS com relatório informativo separado de vulnerabilidades sem correção |
| Resumo do Dependency Review | `dependency-review` | Comentário na PR (`comment-summary-in-pr: true`) |

Não baixei os artefatos nesta rodada (já inspecionados na PR #24, ver `docs/engineering/execution-plan.md` e a nota [2026-12-10-phase-5-4-5-5-ci-security](../../ai-sessions/2026-12-10-phase-5-4-5-5-ci-security.md)).

## 4. Proposta de configuração (**NÃO aplicada — aguarda sua autorização**)

Ruleset (ou branch protection clássica) para `main`:

| Regra | Valor proposto | Motivo |
|---|---|---|
| Exigir PR antes do merge | Sim | Nada entra na `main` sem CI |
| Checks de status obrigatórios | `build-test`, `quality`, `mutation`, `clean-start`, `security`, `dependency-review` | São os jobs/checks reais; os nomes devem ser exatamente os mostrados em `statusCheckRollup` |
| SonarCloud Code Analysis | Opcional (hoje "informativo" em `quality-gates.md`) | Decisão do autor |
| Exigir branch atualizada antes do merge (*strict*) | Sim | Evita "verde" em base antiga (relevante para B-04) |
| Bloquear force push e deleção da `main` | Sim | Alinha com a regra 2 do `AGENTS.md` |
| Aprovação de revisão obrigatória | Decisão do autor | Autor único: exigir 1 aprovação o impediria de mergear a própria PR sem *bypass* |
| Permitir *bypass* ao administrador | Decisão do autor | Se não houver, falha de infraestrutura como a da PR #25 bloqueia o merge até reexecutar o job |

**Consequências a aceitar:** (1) uma falha de rede como a da PR #25 passa a **bloquear** o merge até a reexecução do job (`gh run rerun`); (2) o job `dependency-review` só roda em PR, então só pode ser exigido como check de PR (é o caso); (3) `concurrency.cancel-in-progress` cancela runs de PR antigos — um check cancelado não conta como aprovado.

Para fechar B-02 (depois da sua configuração), a evidência a anexar é: (a) captura da regra/ruleset ou saída de `gh api repos/silvars/itau-people-management-service/branches/main/protection` (ou `…/rulesets/<id>`), e (b) uma PR de teste **descartável**, com um check vermelho, que o GitHub se recuse a mergear (*merge blocked*) — a PR de teste é ação do autor.

## 5. B-04 (main 100% verde) — estado parcial

- `main@3e164a7` (merge da PR #24): 5 jobs do CI + SonarCloud `success` ([run 48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492)).
- `main@3f84798` (merge da PR #25): CI do `push` `success` ([run 48688854209](https://github.com/silvars/itau-people-management-service/actions/runs/48688854209)), consultado em 2026-12-11.
- **Não conta como B-04 final**: o commit a verificar é o da `main` **depois da integração autorizada desta fase**. Um PR verde não prova a `main` verde pós-merge (spec §10).
- **Checks opcionais/ignorados a listar no registro final:** SonarCloud Code Analysis (informativo), jobs `Dependabot Updates` (do GitHub, não do `ci.yml`), e o `mutation` vermelho no head da PR #25.

## 6. Estado vigente (consulta somente leitura em 2026-12-11) — ruleset com checks obrigatórios

| Item | Valor | Fonte |
|---|---|---|
| Ruleset | `main-protect` (id `29246477`), `enforcement: active`, `bypass_actors: []`, `updated_at` 2026-12-10T23:28:05-03:00 | `gh api repos/silvars/itau-people-management-service/rulesets/29246477` |
| Regras | `deletion`, `non_fast_forward`, `pull_request` (`required_approving_review_count: 0`), `required_status_checks` | idem |
| Checks obrigatórios | `build-test`, `quality`, `clean-start`, `mutation`, `security` (todos com `integration_id` 15368 = GitHub Actions); `strict_required_status_checks_policy: true` | idem |
| **Fora** da lista | `dependency-review` (workflow separado, só em PR) e SonarCloud | idem; decisão do autor (§4, proposta original incluía `dependency-review`) |
| `main` verde pós-merge da PR #27 | `main@2558026847fb0b054c6a4c9f465f9529e71df759`, [run 48697013134](https://github.com/silvars/itau-people-management-service/actions/runs/48697013134), evento `push`, `success` nos 5 jobs | `gh run view 48697013134` |

**Ordem dos fatos (importante):** a PR #27 foi mergeada em 2026-12-10 23:17:55 (-03) e o ruleset recebeu os checks em 23:28:05 (-03). **Logo, o merge da PR #27 não prova o bloqueio**, e o run 48697013134 prova só que o CI daquele commit ficou verde.

**O que está provado e o que não está**
- **Configurado e ativo:** sim (leitura da API).
- **Check vermelho impede o merge:** **não demonstrado.** Evidência faltante (ação do autor): uma PR **descartável** com um check vermelho (por exemplo, uma das injeções de [violation-injection](violation-injection/README.md) empurrada **numa branch descartável**, nunca na `main`), mostrando o GitHub com "merge blocked"; depois, fechar a PR sem mergear e apagar a branch. Sem isso, a frase correta é "exigido por configuração".
- **Consequência já conhecida:** falha de infraestrutura (como o `wget` do Wrapper na PR #25) passa a bloquear até reexecutar o job; sem *bypass*, não há atalho.
- **B-04 (`main` verde no commit final):** ainda **PARCIAL** — o commit final da Fase 5.6 não existe até esta branch ser integrada.
