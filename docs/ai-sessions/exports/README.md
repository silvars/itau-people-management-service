# Exportações sanitizadas de sessões reais de IA

Três sessões reais, as mesmas que sustentam os casos 1 a 3 de [AI_USAGE §6.1](../../../AI_USAGE.md). Servem de **prova primária** do uso de agentes: o prompt do autor e a resposta do agente, na ordem em que ocorreram. Notas de sessão (resumos escritos) continuam em [docs/ai-sessions/](../README.md); aqui estão as **conversas**.

| Sessão | ID | Turnos | Período (UTC−3) | Tamanho |
|---|---|---|---|---|
| [Fase 4.5 — `ON CONFLICT` × H2 (sucesso)](2026-12-09-phase-4-5-h2-on-conflict-fix.md) | `76132775…` | 10 | 2026-12-09 18:26 → 2026-12-09 19:19 | 45 KB |
| [Fase 5.3 — PIT do `domain` (sucesso)](2026-12-10-phase-5-3-mutation-testing-domain.md) | `c5f8c25a…` | 9 | 2026-12-10 18:20 → 2026-12-10 19:02 | 47 KB |
| [Fase 5.2 — correções sem execução (malsucedido)](2026-12-10-phase-5-2-quality-hardening-fixes.md) | `b1af7184…` | 21 | 2026-12-10 12:49 → 2026-12-10 17:50 | 132 KB |

## Origem e ferramenta

- **Fonte:** histórico local de sessões do **GitHub Copilot** (Copilot SDK no VS Code) na máquina do autor, armazenamento de sessões (`session-store.db`), tabelas `turns` (prompt e resposta por turno, com carimbo de hora) e `assistant_usage_events` (modelo e tokens por chamada). A exportação foi feita em 2026-12-11 por consulta **somente leitura** (cópia do banco), sem alterar o histórico.
- **Ferramenta:** Copilot SDK no VS Code — **não** o Claude Code. **Modelos:** `claude-sonnet-5.5` e `claude-sonnet-5` (a troca durante a sessão consta dos eventos de uso; cada arquivo traz a contagem por modelo). Esses nomes vêm dos eventos de uso do histórico; os próprios arquivos de nota e os *trailers* de commit anteriores diziam "modelo não identificado".
- **Papéis:** os prompts são do **autor** (inclusive os longos, colados de planos escritos fora da ferramenta); as respostas são do **agente**. Não há, nesse histórico, as revisões feitas por outras ferramentas (ex.: ChatGPT), citadas em [AI_USAGE §1](../../../AI_USAGE.md).

## O que foi preservado e o que não

- **Preservado:** todos os turnos de cada sessão, na ordem, com prompt e resposta final **sem edição de conteúdo** além da sanitização abaixo. Um turno sem resposta final registrada no histórico está marcado como tal (não foi preenchido).
- **Não incluído (limitação):** as chamadas de ferramenta intermediárias (arquivos lidos, comandos executados e suas saídas), que o histórico exportável não guarda; por isso as respostas citam resultados de comandos que o leitor não vê aqui. A evidência de execução está nos [relatórios de fase](../../evidence/phase-5-6/README.md) e nos logs citados em cada nota.
- **Não exportadas:** as outras 17 sessões do projeto continuam apenas no histórico local do autor. Foram escolhidas as três que sustentam os casos do diário; exportar as demais é possível pelo mesmo método, mas não foi feito nesta rodada.

## Sanitização aplicada

Aplicada por script sobre prompts e respostas, com verificação posterior (padrões de segredo, Gitleaks sobre o diretório, revisão dos padrões de e-mail e de caminho):

| Tratamento | Ocorrências |
|---|---|
| Caminho da pasta pessoal do autor (`/Users/<usuário>`) substituído por `<HOME>` | 24 |
| Links Markdown para **caminhos do repositório** convertidos em texto (`texto (`caminho`)`), porque fora do contexto original seriam links quebrados: 30 relativos + 16 que apontavam para a pasta pessoal (já mascarada) | 46 |
| Credenciais, tokens (GitHub, AWS, *bearer*), chaves privadas | 0 encontrados |
| E-mails reais | 0 encontrados; os endereços `…@example.test` são **sintéticos** do projeto e foram mantidos |
| Gitleaks (`dir`, v8.30.1) sobre este diretório | nenhum achado |

Espaços no fim de linha foram removidos (só formatação). Não foram removidos nomes de classes, mensagens de erro, comandos nem comentários técnicos. Os caminhos de arquivos citados nas respostas refletem o repositório **no dia da sessão** (alguns documentos foram depois arquivados em [docs/archive/](../../archive/README.md)).

## Como reproduzir

Consulta usada (SQLite, somente leitura): `select turn_index, timestamp, user_message, assistant_response from turns where session_id = '<ID>' order by turn_index;`, seguida da sanitização acima. O histórico original não faz parte do repositório.
