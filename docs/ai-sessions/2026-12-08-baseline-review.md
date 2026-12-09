# Sessão — Revisão posterior do baseline `Department`

> Registro contemporâneo (2026-12-08, ~21:34–21:50 UTC−3). **Revisão POSTERIOR**: não altera a evidência original do baseline ([sessão F2](2026-12-08-phase-2-baseline.md), [achados §A](baseline-findings.md), tag `baseline/phase-2-department` → commit `77edd11`).

## Metadados

| Item | Valor |
|---|---|
| Ferramenta / modelo | GitHub Copilot CLI / modelo não identificado (mesma sessão `07d64e3f-…`) |
| Tarefa | Aplicar a revisão do autor ao baseline: Seção B, tradução de erros por camada, errata de `DepartmentView.from`, busca de referências, mutante de `hashCode` |
| Skills usadas | **Nenhuma** (não existem; Fase 3 **não** iniciada) |
| Commits / PR | `08bad75` (refatoração) e commits de documentação desta revisão — PR de revisão (ver `AI_USAGE.md`); tag `baseline/phase-2-department` em `77edd11` |
| Export | Pendente |

## O que foi feito

1. **Seção B** de `baseline-findings.md`: avaliação de F1–F12, busca de referências, direção do autor e §B.4 (`hashCode`); texto original da Seção B e toda a Seção A **preservados**; a revisão aparece como bloco "atualização posterior". Errata no §D.4 **sem apagar** o texto original; resolução das questões em §D.R.
2. **Busca de referências** sistemática (membros declarados em produção × referências em produção/teste). Achados: `DepartmentView.from` **é usado** (`CreateDepartment.java:60`) — afirmação original incorreta; `Department.restore` realmente sem uso em produção; demais zeros são pontos de entrada de framework.
3. **Tradução de erros por camada** ([ADR-0017](../adr/0017-error-translation-by-layer.md), [SPEC §5.3](../spec.md)) com o exemplo de nome duplicado → 409, e refatoração do código.
4. **PIT**: o único sobrevivente (`hashCode` → `0`) mantido como justificativa válida (§B.4); sem teste artificial.

## Resultados (medições posteriores)

| Medição | Resultado |
|---|---|
| `./mvnw clean verify` | **66 testes, 0 falhas** (`domain` 24, `application` 11, `interfaces` 3, `app` 28) |
| Cobertura agregada (unit + IT) | 210/211 linhas = **99,5%**; `domain` 100% linhas / 23 de 24 ramos; `application` 100%/100% |
| PIT (`domain`) | 24 mutantes, 23 mortos (95,8%); **mesmo e único sobrevivente** |
| `interfaces` importa `domain`? | Nenhum import (busca em `interfaces/src`) |
| **Clean start no repositório real** (`main` em `b33eb28`, pré-revisão; Maven vazio; `--with-tests`) | **`CLEAN START OK`** — 10/10 verificações; 52 testes. Esta é a 1ª execução contra o repositório real (a de ontem foi em clone temporário). Duração não cronometrada |
| **Clean start sobre o commit da revisão** (`08bad75`, clone da branch; Maven vazio; `--with-tests`) | **`CLEAN START OK`** — 10/10; 66 testes |

## Problemas encontrados nesta revisão

- A afirmação do baseline sobre `DepartmentView.from` estava errada (sinalizada pelo autor; ver `AI_USAGE.md` intervenção 3).
- A divisão de responsabilidades do baseline (conflitos lançados pela aplicação, sem exceção de domínio) divergia da decisão do autor (ver intervenção 4).
- Nenhuma falha de teste ou de build durante a refatoração além de ajustes triviais de compilação durante a escrita (um *replace* de texto que não casou e foi refeito).

## Limites

- Clean start na branch usou um **clone do repositório local** (HEAD da branch), não do GitHub, porque a branch ainda não estava mergeada; o do `main` usou a URL do GitHub.
- O autor não fez revisão linha a linha registrada; o que está registrado como decisão dele são as direções citadas em `baseline-findings.md` §B.3.
- Mesma sessão e mesmo agente do baseline.
