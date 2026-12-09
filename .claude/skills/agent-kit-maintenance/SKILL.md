---
name: agent-kit-maintenance
description: Orienta como criar, alterar, revisar e aposentar skills do Agent Engineering Kit do People Management Service — checklist de evidência de origem, escopo e não-escopo, exemplos reais, comando de validação, `kit-lint`, CHANGELOG e atualização do índice (`docs/agent-kit/README.md`) e do `AI_USAGE.md`. Use antes de criar uma skill nova, ao editar uma skill existente, ao revisar o kit (1ª aplicação registrada em `docs/ai-sessions/`) ou quando `scripts/kit-lint.py` falhar. Não use para regra de negócio, onde o código fica ou contrato HTTP — isso é das skills de camada; esta é a única que trata do próprio kit.
metadata:
  version: "1"
  owner: engineering
---

# agent-kit-maintenance — manutenção do próprio kit

Problema: skills envelhecem, divergem do código real, crescem sem controle, e ninguém documenta como mudar uma sem quebrar outra ou o índice. Decisão: `agent-kit-plan.md §2.9` e `phase-3-plan.md §0.8`, ambas citando o kit como entregável que precisa de manutenção verificável (ADR-0011 item 7, `Proposta`). **Sem falha real observada** que a motive: é derivada de política/necessidade documentada, não de um achado `F#`/`O-#`/`Int#`/`L#` — registre assim, não fabrique uma origem que não existe.

## Quando aplicar
Ao criar uma skill nova, ao alterar uma existente (regra, exemplo, comando, relação), ao decidir aposentar uma, ou ao revisar o kit inteiro (prevista uma vez ao final da Fase 3, repetível depois). Também ao investigar uma falha do `scripts/kit-lint.py`.

**Não aplique** para: decidir regra de negócio (`domain-modeling`), onde o código fica (`architecture-boundaries`), contrato HTTP (`api-contract`) ou qualquer conteúdo de produto — isto é meta: trata do kit, não do sistema.

## Checklist de criação ou alteração de skill
1. **Evidência de origem.** Aponte um achado real (`F#`, `O-#`, `Intervenção N`, `L#`, `G#` em `docs/ai-sessions/baseline-findings.md`, `AI_USAGE.md` ou `docs/engineering/clean-code-lessons.md`/`quality-gates.md`) ou registre explicitamente "derivada de política/necessidade" quando não houver falha (como nesta própria skill). **Nunca** invente uma falha da v1 que não ocorreu — é a mesma regra que o `kit-lint` aplica ao CHANGELOG (anti-fabricação).
2. **Dá para impor automaticamente?** Se a regra pode virar ArchUnit, enforcer, JaCoCo ou o próprio `kit-lint`, a trava vem **primeiro** (ADR-0012); a skill só explica onde e por quê.
3. **Escopo e não-escopo.** Declare "Quando aplicar" e "Não aplique para", citando as skills irmãs por nome. Duas responsabilidades só se combinam com justificativa explícita (ver `agent-kit-plan.md §3` para os casos já rejeitados).
4. **Exemplos reais.** Toda regra aponta para um arquivo, classe, teste ou comando que existe **hoje** no repositório — não para código hipotético. `kit-lint` verifica isso por busca (não verifica se a conclusão está certa).
5. **Comando de validação executável e executado.** O bloco "Como validar" só cita `./mvnw -pl <módulo>`, `make <alvo>` ou `scripts/<script>.sh` que existem; e o comando foi **de fato rodado** antes de a skill ser dada como pronta (AGENTS.md, regra 3).
6. **Frontmatter portátil e válido.** `name` = nome da pasta; `description` sem `<`/`>`, até 1.536 caracteres; `metadata.version`/`owner` presentes. Um frontmatter com `: ` dentro de um escalar simples **não é YAML válido** mesmo que pareça (O-31) — rode `scripts/kit-lint.py` para provar.
7. **Tamanho.** `SKILL.md` até ~150 linhas; detalhe, fundamentação e CHANGELOG vão para `docs/agent-kit/<skill>.md` (14 itens do `AGENT_EXECUTION.md §6`).
8. **`kit-lint` verde.** `python3 scripts/kit-lint.py` sem erro antes de considerar a skill (ou a alteração) pronta.
9. **CHANGELOG com evidência.** Toda entrada nova em `docs/agent-kit/<skill>.md` cita o motivo e a evidência (achado real ou decisão do autor), nunca só "melhoria".
10. **Índice e `AI_USAGE.md`.** Atualize a linha da skill em `docs/agent-kit/README.md §1` e registre a criação/mudança em `AI_USAGE.md §5` (evolução das skills), com fatos, não intenção.
11. **Relação simétrica.** Se a skill A passa a citar a skill B em "Relação com outras skills", B cita A de volta — a menos que B seja explicitamente "Transversal" (todas apontam para ela, ela não precisa listar cada uma; hoje é o caso de `testing-and-verification`).

## Aposentadoria de uma skill
Não existe skill aposentada hoje (v1 inteira em uso). Quando ocorrer: mover `.claude/skills/<nome>/` e `docs/agent-kit/<nome>.md` para fora do índice **sem apagar o histórico** (CHANGELOG final registra o motivo e a data), remover a linha do índice, rodar `kit-lint` para confirmar que nada mais referencia a skill removida.

## Como validar
```bash
python3 scripts/kit-lint.py          # conteúdo de todas as skills + consistência do índice e do settings.json
/bin/bash scripts/test-kit-lint.sh   # prova que o kit-lint reprova fixtures ruins (seção vazia, referência
                                      # quebrada, relação assimétrica, CHANGELOG sem evidência, entre outras)
```
Verde no `kit-lint` prova estrutura, referências e consistência; **não prova** que o conteúdo da skill está certo — isso continua sendo revisão humana e prova de uso (Fase 4/5).

## Relação com outras skills
Transversal: esta é a única skill que trata do kit em si, não do sistema. Toda skill de camada (`architecture-boundaries`, `domain-modeling`, `application-use-cases`, `persistence-and-migrations`, `api-contract`, `testing-and-verification`, `secure-data-handling`) passa por este checklist quando é criada ou alterada, mas não precisa citá-la de volta.

## Evoluir e manter
Esta skill muda quando o próprio `kit-lint` ganha uma regra nova (o checklist aqui precisa listar a mesma coisa que o lint impõe) ou quando uma skill real envelhecer e precisar de aposentadoria pela primeira vez. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/agent-kit-maintenance.md`.
