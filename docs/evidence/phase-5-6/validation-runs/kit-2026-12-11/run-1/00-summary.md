# Validation Kit — resumo da execução (full, 20261211-034441-57396)

Resultado geral: **PASS** (todas as etapas obrigatórias foram executadas e terminaram em OK)
Código de saída final: **0** (sem falha obrigatória)

## Índice da execução

| # | Etapa | Status | Obrigatória | Duração | Log / motivo |
|---|---|---|---|---|---|
| 1 | ambiente | OK | não | 0s | env/versions.txt |
| 2 | git | OK | não | 0s | env/git.txt |
| 3 | migrations-imutaveis | OK | sim | 1s | build/migrations.log |
| 4 | maven-verify | OK | sim | 137s | build/verify.log |
| 5 | copiar-relatorios-jacoco | OK | não | 0s | build/jacoco* |
| 6 | shellcheck | OK | sim | 1s | build/shellcheck.log |
| 7 | pit-domain | OK | sim | 36s | mutation/pit.log |
| 8 | resumo-mutacoes | OK | não | 0s | mutation/mutation-summary.txt |
| 9 | docker-compose-up | OK | sim | 64s | integration/compose-up.log |
| 10 | smoke | OK | sim | 24s | integration/smoke.log |
| 11 | outbox-kafka-evidencia | OK | não | 20s | integration/kafka-outbox-evidence.log |
| 12 | local-mode-package | OK | não | 21s | integration/local-mode/package.log |
| 13 | local-mode-smoke | OK | não | 2s | integration/local-mode/smoke.log |
| 14 | local-mode-regressao-historica | OK | não | 0s | integration/local-mode/app.log |
| 15 | gitleaks | OK | sim | 4s | security/gitleaks.log |
| 16 | trivy-fs | OK | sim | 4s | security/trivy-fs.log |
| 17 | trivy-imagem | OK | sim | 75s | security/trivy-image.log |
| 18 | dependency-review | NOTRUN | não | — | só roda no GitHub Actions (dependency-review-action); sem equivalente local, por decisão de design |

