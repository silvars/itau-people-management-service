# Sessão — Fase 2b: execução local simples e completa (sem skills)

> Registro contemporâneo (2026-12-08, ~20:38–21:00 UTC−3). **Somente fatos observados.** Etapa **separada** do baseline `Department` ([sessão F2](2026-12-08-phase-2-baseline.md)), que continua aguardando revisão humana.

## Metadados

| Item | Valor |
|---|---|
| Ferramenta / modelo | GitHub Copilot CLI / **modelo não identificado** (sessão local `07d64e3f-8d63-425d-b847-d07c2871166e`, a mesma das fases anteriores) |
| Tarefa | Tornar a execução local um **critério de aceite** (PRD §7A, EXE-01…EXE-12) e entregar dois caminhos documentados e testados: modo local (Java 21 + H2, sem Docker) e modo completo (Docker Compose) |
| Pedido do autor | Healthchecks e ordem de subida; migrations automáticas; seed sintético; Swagger; comandos simples de teste; README (setup, execução, troubleshooting, limpeza); validação de clean start; H2/Kafka-em-processo **não** podem ser apresentados como prova |
| **Skills usadas** | **Nenhuma** (não existem; baseline sem skills continua valendo) |
| Commits / PR | Durante a sessão: nenhum (sem autorização). **Depois**, com autorização do autor: commit `1120197` ("feat: fase 2b …", trailer `Skills: none`), PR [#3](https://github.com/silvars/itau-people-management-service/pull/3) (base: #2; **mergeado** em 2026-12-08, após correção do Sonar S2068 — ver AI_USAGE O-18) |
| Export da sessão | **Pendente** |

## Decisões do agente que o autor precisa confirmar

1. **Kafka fora do Compose por enquanto.** O app só passa a usar Kafka na fatia 4.5; adicionar o contêiner agora seria decorativo e enganoso. EXE-11 ficou como **critério pendente explícito**. *(O autor pediu "API, PostgreSQL, Kafka e todas as dependências"; entreguei API + PostgreSQL e adiei o Kafka — fácil de inverter se preferir ver o contêiner desde já.)*
2. **Clone "novo" simulado.** O repositório real não tem commits; validei clonando um repositório Git **temporário** em `/tmp` com a árvore que seria commitada. Repetir no repositório real após o commit.
3. `Makefile` como camada fina sobre comandos reais (README lista ambos). Não funciona em Windows nativo.

## O que foi produzido

Perfis `local` (H2) e `docker`, seed sintético repetível (`db/seed/R__seed_departments.sql`), springdoc 3.2.1 (Swagger), `LocalModeNotice` (aviso na subida), `OpenApiConfiguration`, `info.people.mode` em `/actuator/info`, `Dockerfile` multi-stage (usuário não-root, HEALTHCHECK, `jarmode=tools`), `.dockerignore`, `docker-compose.yml` (API + PostgreSQL, `depends_on: service_healthy`, `--wait`, portas configuráveis), `Makefile`, `scripts/smoke.sh`, `scripts/verify-clean-start.sh`, `README.md`, [ADR-0016](../adr/0016-execution-modes-local-and-compose.md). Testes novos: `LocalModeSmokeTest` (4) e 1 teste de seed ausente no perfil padrão. **Total: 52 testes** (`domain` 20, `application` 5, `app` 27).

## Verificações executadas (resultados reais)

| Verificação | Resultado |
|---|---|
| `LocalModeSmokeTest` (H2, sem Docker) | 4/4: health, `info`, seed (409), criação, Swagger UI e OpenAPI |
| `make test-fast` | verde |
| Modo B: `docker compose up -d --build --wait` a frio | app e postgres `healthy` em **3 min 9 s**; imagem 382 MB; processo como `uid=10001(people)` |
| `make up` / `make smoke` / `make down` (com cache) | `up --wait` em **37 s**; smoke OK; `down -v` remove contêineres, rede e volume (0 remanescentes) |
| `make local` com `DOCKER_HOST` inválido + `make smoke` | API sobe e smoke **OK**; aviso `PERFIL LOCAL` presente; `/actuator/info` informa "NÃO prova concorrência, Outbox nem Kafka" |
| Perfil **padrão** + PostgreSQL do compose (comando do `development-environment.md`) | `POST` cria (201); `Recursos Humanos` também 201 (**seed ausente**); `info` = "sem dados de demonstração" |
| **Clean start**: `verify-clean-start.sh` sobre clone do repositório temporário, `--fresh-m2 --with-tests` | **`CLEAN START OK` em 6 min 29 s**: `mvnw -v`, testes rápidos, modo local sem Docker (build, smoke, aviso), modo compose (up --wait, smoke, down -v, sem contêineres), `mvnw verify` (27 ITs) |
| **Teste negativo** do validador (clone sem o seed) | **`CLEAN START FALHOU`**, com a falha localizada em "seed carregado (esperado 409, obtido 201)" |

## Problemas encontrados (reais)

| # | O que aconteceu | Detecção | Correção |
|---|---|---|---|
| G1 | O 1º `smoke.sh` falhou em "criar departamento" (400). A API estava certa (recebeu corpo inválido): **bug do script**. O `bash` do macOS é a **3.2**, que expande chaves e quebra o JSON ao aninhar aspas dentro de `$( ... )` dentro de aspas | `FAIL` do smoke; reprodução manual com `curl` (funcionava) e `bash -x` (mostrou o corpo truncado) | Script reescrito sem aninhamento (portável para bash 3.2); ADR-0016 passa a exigir portabilidade bash 3.2 |
| G2 | Meu 1º diagnóstico do smoke poderia ter culpado a API; foi preciso isolar com `curl` direto antes de concluir | — | Registro do método: confirmar a API de forma independente antes de alterar código |
| G3 | Avisos `SpringDoc ... endpoint is enabled by default` na subida do compose | inspeção do log do app | **Não corrigido**: aviso informativo; documentado no troubleshooting; decisão de desabilitar em produção fica para depois |

**Funcionou na primeira tentativa (sem correção):** perfil H2 com as migrations existentes (`timestamp with time zone`, constraints) e o seed idempotente em H2 e PostgreSQL; `Dockerfile` (inclusive `jarmode=tools extract`); healthchecks e `--wait`; o script de clean start (sem falhas na 1ª execução completa).

## Limites

- Clone **simulado** (repositório temporário); não o repositório real. **EXE-09 deve ser repetido após o 1º commit** e no CI.
- **EXE-11 (Kafka no Compose) pendente**; EXE-12 só em parte (modo A não cronometrado isoladamente; `--fresh-m2` não limpa o cache de camadas do Docker).
- O README **não** foi revisado por humano; a seção de troubleshooting foi escrita a partir das falhas e dos comandos executados, mas nem toda linha foi reproduzida (ex.: porta ocupada e Docker desligado **não** foram provocados).
- Mesmo agente, mesma sessão, mesmas confundidoras do [baseline](2026-12-08-phase-2-baseline.md).

## Atualização de status — resultado do clean start no repositório real (2026-12-08, posterior)

> Os resultados e limites acima (clone temporário, 6 min 29 s, 52 testes) são os **originais e não foram alterados**; esta seção apenas acrescenta evidências posteriores.

| Verificação posterior | Resultado |
|---|---|
| `scripts/verify-clean-start.sh` sobre o GitHub (`main@b33eb28`, Maven vazio, `--with-tests`), pelo agente | **OK 10/10** (testes rápidos, modo local sem Docker, Compose com healthchecks, smoke, limpeza, `verify` com 52 testes). Duração não cronometrada |
| Mesmo script sobre o commit da revisão (`08bad75`, 66 testes), pelo agente | **OK 10/10** (clone local da branch) |
| Clean start pelo autor no GitHub (clone limpo, Java 21), relato do autor | **OK**: testes rápidos, perfil local, startup/smoke, Compose com healthchecks, smoke do Compose, limpeza e `mvnw verify` (sem log arquivado) |

- **EXE-09** deixa de ser "pendente no repositório real". **EXE-11 (Kafka no Compose)** continua pendente e **obrigatório** (decisão do autor, [ADR-0016](../adr/0016-execution-modes-local-and-compose.md)). EXE-12 segue parcial (tempos não cronometrados).
- **Status:** Fase 2b **tecnicamente encerrada e aprovada pelo autor**, junto da Fase 2.
