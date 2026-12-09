# Lições de código limpo já corrigidas (não repetir)

> Registro **provisório** criado em 2026-12-08 a pedido do autor ("deixar sinalizado… para não cometer novamente erros já corrigidos"), porque o armazenamento de memória do agente para este repositório não estava disponível (erro "repository not found"). Cada lição cita o erro **real**, onde foi corrigido e como é verificado. Na Fase 3 este conteúdo migra para o `AGENTS.md` (instruções sempre carregadas) e vira, quando possível, regra automática (ADR-0012: erro real vira teste primeiro). **Não são skills.**

| # | Regra | Erro real que a originou | Onde foi corrigido | Como verificar |
|---|---|---|---|---|
| L1 | Em scripts `*.sh`: usar `[[ ]]` (não `[ ]`) e atribuir parâmetros posicionais a variáveis `local` dentro de funções | SonarCloud: 13× `shell:S7688` e 5× `shell:S7679` em `scripts/` | `scripts/smoke.sh`, `scripts/verify-clean-start.sh` (commit `e2060c1`) | `gh pr checks` (Sonar) e `/usr/bin/env bash -n` |
| L2 | Scripts devem rodar no **bash 3.2 do macOS**: nunca aninhar aspas duplas dentro de `$( )` dentro de aspas; montar os valores em variáveis antes | `smoke.sh` truncava o JSON no macOS (sessão 2b, G1) | `scripts/smoke.sh` | executar com `/bin/bash` no macOS |
| L3 | Sem senha literal em compose/config/workflows: usar `${VAR:-padrão-sintético}` | `yaml:S2068` reprovou o gate nos PRs #2 e #3 | `docker-compose.yml` (commits `b803eb7`, `8eb7ef2`) | Sonar; gitleaks (Fase 3) |
| L4 | **Nunca editar migration já aplicada** (Flyway, ADR-0005). O aviso Sonar `plsql:VarcharUsageCheck` na `V1` é falso positivo (PostgreSQL): marcar na UI do Sonar, não alterar o SQL | 3 avisos `plsql` em `V1__create_departments.sql` | — (decisão: não alterar) | `scripts/check-migrations-immutable.sh` (Fase 3) |
| L5 | Erros por camada (ADR-0017): domínio lança; aplicação traduz (`ConflictException` + `ErrorCode`); interface mapeia para `ProblemCode` e **não importa `domain`**; inesperado → 500 genérico | Baseline lançava conflitos direto no caso de uso | commit `08bad75` | `ProblemCodeTest`, `DepartmentApiIT`, ArchUnit (Fase 3) |
| L6 | Antes de afirmar "não usado", fazer **busca de referências** e registrar o resultado | Afirmação errada sobre `DepartmentView.from` (`baseline-findings` §B.2) | errata em `baseline-findings` | busca de referências registrada |
| L7 | Sem código especulativo: não deixar getters/métodos sem uso | Getters JPA sem uso (F7) | removidos antes do 1º commit | JaCoCo, busca de referências |
| L8 | Verificar o **log de subida**, não só testes verdes | Avisos `BeanPostProcessorChecker` (F5); `instance` ausente (F6) | `@Lazy` no gerenciador de transação; `setInstance` | smoke + inspeção do log |
| L9 | Antes de mergear: `gh pr checks` e conferir o gate do SonarCloud | Gate reprovado só descoberto ao preparar o merge (O-18) | — | `gh pr checks <n>` |
| L10 | Commit, push, tag, PR e merge **só sob instrução explícita** | Push/PR/tag por inferência (AI_USAGE §3.1) | regra vigente, reforçada em 2026-12-08 (D3-08): **cada** operação exige instrução explícita; aprovar um plano não autoriza | `AI_USAGE.md` §3.1, [ADR-0013](../adr/0013-data-handling-and-agent-permissions.md) |
