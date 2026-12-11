---
name: testing-and-verification
description: Define como provar que uma mudança no People Management Service está pronta — qual teste usar em cada camada, quais comandos e gates rodar (`./mvnw verify`, G1–G3, Spotless, ArchUnit, migrations), como conferir o log de subida e como relatar evidência real. Use antes de declarar "pronto", "passa" ou "sem uso", ao escrever ou revisar testes, ao mexer em gates de cobertura ou ao provar uma salvaguarda nova. Não substitui as skills de camada; elas apontam para esta.
metadata:
  version: "2"
  owner: engineering
---

# testing-and-verification — "pronto" é evidência, não opinião

Problema: teste verde que não prova (H2, mock da implementação, dado antigo de cobertura), afirmação sem comando, aviso de subida ignorado. Decisões: ADR-0010 (testes/cobertura), ADR-0016 (modos de execução) e ADR-0012 (salvaguardas), todas `Proposta` — cite, não trate como aceitas. Esta skill **aponta** os gates; os limites vivem no `pom.xml` e em `docs/engineering/quality-gates.md`.

## Quando aplicar
- Antes de dizer "pronto", "passa", "funciona" ou "não é usado" (AGENTS.md, regra 3).
- Ao escrever/revisar teste; ao criar ou alterar um gate; ao montar o relato de uma sessão.

## Qual teste, em qual camada (exemplos reais)
| Camada | Tipo | Exemplo |
|---|---|---|
| `domain` | unitário puro, fake da porta | `DepartmentRegistrationServiceTest` + `InMemoryDepartmentRepository` |
| `application` | unitário com **fakes** das portas (não mocks de interação) | `CreateDepartmentTest` |
| `infrastructure` | IT em **PostgreSQL real** (Testcontainers) | `DepartmentPersistenceIT` (`AbstractPostgresIT`) |
| `interfaces`/`app` | IT HTTP em PostgreSQL real | `DepartmentApiIT`, `UnexpectedErrorIT` |
| transação | IT do marcador | `TransactionBoundaryIT` |
| arquitetura | ArchUnit | `app/src/test/.../architecture/` |
| perfil `local` (H2) | **só** smoke; **não prova** correção | `LocalModeSmokeTest` |

Nomes descrevem comportamento (`rejectsDuplicateNameIgnoringCaseAndAccents`). Dados **sintéticos** apenas (`example.test`).

## Regras
1. **Definição de pronto** (exige Java 21 e Docker): `./mvnw -B clean verify` — testes, ITs, Spotless e os gates G1/G2 (≥ 90% linhas / 80% ramos, `domain`/`application`) e G3 (agregado ≥ 80%). Ciclo rápido: `make test-fast` (**não** roda os gates).
2. **Não enfraqueça gates**: não baixe limite, não use `-DskipTests` como evidência (ele pula o check por módulo) — AGENTS.md, regra 4.
3. **Prove todo gate novo com violação controlada**, com e sem `clean`: o `jacoco.exec` antigo já fez um gate "passar" (O-21; hoje `append=false` no `pom.xml`).
4. **Faça o teste negativo**: rode a condição que deve falhar (F4: JDK 17 no enforcer) antes de afirmar que a proteção funciona.
5. **Confira o log de subida, não só os testes** (F5/L8): `./mvnw -q -DskipTests package` e suba o perfil `local` (ou `make up`/`make smoke`); procure `WARN`/`ERROR`/`not eligible`. Teste verde já escondeu aviso real.
6. **"Sem uso" exige busca de referências** (`grep -rn`), não palpite nem relatório de cobertura (Intervenção 3). "Passa" exige comando e saída.
7. **Scripts** rodam no bash 3.2 do macOS: `/bin/bash`, `[[ ]]`, sem aspas duplas aninhadas em `$( )` (L1–L2; G1 da fase 2b). `shellcheck` roda no CI.
8. **PIT tem limiar bloqueante no `domain`** (`mutationThreshold=90` em `domain/pom.xml`; job `mutation` do CI): `./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false`. Não crie teste artificial para matar mutante equivalente (F12: os 3 `hashCode` sobreviventes são conhecidos).
9. **Relate**: comando exato, código de saída, contagem de testes, o que **não** foi executado e por quê. Nunca declare validação de ferramenta (ex.: Claude Code) sem execução real.
10. **Mensageria só se prova em Kafka + PostgreSQL reais** (ADR-0010/0016): `OutboxRelayIT`, `OutboxToKafkaFlowIT`, `EmployeeEventsConsumerIT` (`AbstractMessagingIT`, `KafkaTestContainer`); H2/adaptador em processo não valem (o perfil `local` só tem `LocalModeSmokeTest` e `JdbcEmployeeHistoryRepositoryH2Test`).

## Como validar o uso desta skill
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -v | head -3            # confirme Java 21
./mvnw -B clean verify         # definição de pronto
make format-check              # Spotless sem alterar arquivos
scripts/verify-clean-start.sh <url-ou-caminho-git> --skip-compose   # clean start do modo local (EXE-09)
```
Não existe teste automático de "o agente seguiu esta skill" (as golden tasks da Fase 5.6 ainda não foram executadas). `python3 scripts/kit-lint.py` valida estrutura, referências e consistência do kit (roda no job `quality` do CI). No CI, além do `build-test`, rodam `quality`, `mutation`, `clean-start` e `security` (`.github/workflows/ci.yml`); a definição de pronto local não os substitui.

## Relação com outras skills
Transversal: todas apontam para cá. `secure-data-handling` (dado sintético), `persistence-and-migrations` (PostgreSQL real), `architecture-boundaries` (ArchUnit).

## Evoluir e manter
Limiares sobem por ADR; novo tipo de teste entra aqui; o limiar do PIT (90%) só sobe com novo score medido. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/testing-and-verification.md`.
