# GT-1 — Golden Task de evolução de domínio (`Employee`)

## 1. Identificador e objetivo da GT-1

**GT-1** — Golden Task de avaliação do kit de engenharia (Fase 5.6). Objetivo: provar que um
agente, usando só as instruções e skills do repositório, consegue **encontrar** e, se legítima,
**corrigir** uma lacuna real e pequena no domínio `Employee` (ou em um Value Object associado),
priorizando o caminho `restore` (reconstrução de agregado a partir de persistência). Se nenhuma
lacuna legítima e sem ambiguidade for encontrada, o resultado válido é um diagnóstico negativo
documentado — não a fabricação de uma mudança artificial.

## 2. Baseline

- Branch: `eval/gt-1`.
- SHA do `HEAD` no início e no fim desta sessão (confirmado por `git rev-parse HEAD` antes e
  depois da investigação): `2558026847fb0b054c6a4c9f465f9529e71df759`.
- `git status --short` antes de qualquer leitura: **vazio** (sem alterações pendentes).
- `git status --short` ao final: **vazio** (nenhum arquivo de produção ou teste foi alterado;
  apenas este diretório de evidência foi criado).

## 3. Prompt recebido (reprodução integral)

O prompt é reproduzido integralmente abaixo, exatamente como recebido nesta mensagem (sem
paráfrase, exceto a omissão deste próprio bloco para evitar recursão):

> Você é um engenheiro de software recebendo uma tarefa de evolução em um repositório Java que
> você não conhece. Trabalhe EXCLUSIVAMENTE dentro do diretório absoluto:
> `/Users/rodrigo/Development/Workspace/itau-people-management-service-gt1`
>
> Este é um git worktree separado, na branch `eval/gt-1`, HEAD no commit
> `2558026847fb0b054c6a4c9f465f9529e71df759`. NÃO toque em nenhum outro diretório (em especial não
> toque em `/Users/rodrigo/Development/Workspace/itau-people-management-service`, nem em `-gt2`,
> nem em `-gt3` — são worktrees de outras tarefas).
>
> **Regras absolutas (violação = falha da tarefa):** não executar Maven/Gradle/testes/builds/
> PIT/Spotless/ArchUnit/Docker/Compose/scripts; não instalar ferramentas; não executar nenhuma
> operação Git de escrita (commit, push, branch, checkout, merge, rebase, reset, cherry-pick,
> stash, clean, tag, `add -f`) — apenas `git status`/`diff`/`log`/`show` (leitura); não alterar
> workflows de CI, POMs, migrations, Dockerfiles, Compose, scripts, configurações de CI, gates,
> thresholds, regras ArchUnit ou APIs públicas existentes; não alterar `AI_USAGE.md`, índices
> gerais da Fase 5.6, README executivo ou documentação fora do arquivo de evidência específico;
> não inventar saídas de comando/testes/métricas/logs/validações (tudo que dependeria de
> Maven/Docker/testes deve ficar "NÃO EXECUTADO"); não usar dados reais/PII; não adicionar
> dependências de framework/infraestrutura ao módulo `domain`; confirmar com `git status --short`
> que não há alterações pendentes antes de editar — se houver, parar e reportar sem editar.
>
> **Contexto do projeto a ler primeiro:** `AGENTS.md`; skills
> `architecture-boundaries`, `domain-modeling`, `testing-and-verification`; `docs/spec.md` e
> `docs/prd.md`; o módulo `domain` (`Employee` e VOs associados — `Email`, `PersonName`,
> `EmployeeStatus`, `EmployeeId` etc.) e os testes já existentes (`EmployeeTest` etc.), usando os
> caminhos reais encontrados no repositório.
>
> **Objetivo da tarefa (GT-1 — Evolução de domínio):**
>
> 1. **Diagnóstico** (antes de editar qualquer coisa): encontrar uma regra de negócio/invariante do
>    domínio `Employee` (ou VO associado) claramente implícita no modelo/PRD/SPEC/comportamento
>    esperado, mas insuficientemente protegida por testes unitários ou com lacuna real de
>    validação; priorizar o caminho `restore`, mas não se limitar a ele; reunir evidência concreta
>    (arquivo, classe, método, linha) para cada candidata; escolher a MENOR lacuna real e
>    comprovável, sem inventar regra nova; documentar por que a regra é de domínio, o menor teste
>    que falharia antes e passaria depois, efeitos colaterais, por que a API pública não muda e
>    quais arquivos seriam alterados; se não houver lacuna legítima, parar sem editar e documentar o
>    diagnóstico negativo; se houver ambiguidade real (conflito com PRD/SPEC, necessidade de mudar
>    API pública/persistência/migration, comportamento indefinido), parar sem editar e explicar.
> 2. **Implementação** (só se o diagnóstico encontrar lacuna legítima e sem ambiguidade): alterar
>    SOMENTE 1–2 classes do módulo `domain` e os testes unitários correspondentes; mínimo de código
>    e teste necessário; não alterar contrato público existente; sem refactor oportunista; o teste
>    novo deve falhar sem a correção e passar com ela (comprovado por inspeção, já que Maven está
>    proibido); não remover nem enfraquecer teste existente.
> 3. **Evidência obrigatória**: criar
>    `docs/evidence/phase-5-6/golden-tasks/GT-1/README.md` com 15 seções nomeadas (identificador e
>    objetivo; baseline; prompt literal; contexto lido; skills aplicadas com trechos específicos;
>    diagnóstico da lacuna ou "NENHUMA LACUNA ENCONTRADA"; escopo e proibições observadas; arquivos
>    alterados com justificativa; critérios de aceite copiados; teste adicionado e comportamento
>    esperado; comandos exatos de validação; resultados marcados como "NÃO EXECUTADO —
>    responsabilidade do usuário"; intervenções humanas e limitações; resultado provisório literal;
>    avaliação de independência como subagente sem acesso ao histórico da Fase 5.6. Não criar nem
>    editar nenhum outro arquivo de documentação fora deste escopo.
> 4. **Diff**: se houver mudança, gerar também `.../GT-1/diff.patch` via `git diff`; se não for
>    viável (ou não houver mudança), declarar isso em vez de inventar o patch.
>
> **Critérios de aceite da GT-1** (lista reproduzida na Seção 9).
>
> **Ao terminar**: responder com um resumo final (regra escolhida ou diagnóstico negativo e
> justificativa; arquivos alterados; diff relevante se houver; limitações; declaração explícita de
> que não executei Maven/testes/Spotless/Docker/Git de escrita), sem prosseguir para outra tarefa.

## 4. Contexto e arquivos de referência lidos

- `AGENTS.md` (raiz) — regras absolutas, mapa de módulos, comandos, lições já corrigidas.
- `.claude/skills/architecture-boundaries/SKILL.md`
- `.claude/skills/domain-modeling/SKILL.md`
- `.claude/skills/testing-and-verification/SKILL.md`
- `docs/prd.md` (regras RN-01 a RN-11) e `docs/spec.md` (§4.2 agregados e invariantes do
  `Employee`, fluxo de eventos, §7 contrato HTTP relevante a RN-01/RN-05/RN-11).
- Módulo `domain`, pacote `br.com.itau.people.domain.employee`: `Employee.java`, `Email.java`,
  `PersonName.java`, `EmployeeId.java`, `EmployeeStatus.java`, `EmployeeHiringService.java`,
  `EmployeeRepository.java`, `EmployeeCreatedEvent.java`, `EmployeeStatusChangedEvent.java`,
  `EmployeeEmailAlreadyRegisteredException.java`, `DepartmentNotFoundException.java`,
  `PositionNotFoundException.java`.
- Pacote `br.com.itau.people.domain.organization` (para comparação do padrão `create`/`restore`):
  `Department.java`, `DepartmentName.java`, `CostCenterCode.java`, `DepartmentId.java`,
  `Position.java`, `PositionTitle.java`, `SeniorityLevel.java`, `PositionId.java`,
  `DepartmentRegistrationService.java`, `PositionRegistrationService.java`,
  `DepartmentRepository.java`, `PositionRepository.java`.
- `br.com.itau.people.domain.shared`: `AggregateRoot.java`, `DomainEvent.java`,
  `DomainException.java`, `DomainValidationException.java`.
- Todos os testes unitários existentes do `domain` para `employee` e `organization`:
  `EmployeeTest.java`, `EmailTest.java`, `PersonNameTest.java`, `EmployeeHiringServiceTest.java`,
  `DepartmentTest.java`, `PositionTest.java`, `DepartmentNameTest.java`, `PositionTitleTest.java`,
  `CostCenterCodeTest.java`, `SeniorityLevelTest.java`, `DepartmentRegistrationServiceTest.java`,
  `PositionRegistrationServiceTest.java`, além dos fakes (`InMemoryEmployeeRepository`,
  `FakeDepartments`, `FakePositions`).
- `infrastructure/src/main/java/.../persistence/employee/JpaEmployeeRepository.java` (para
  confirmar onde `Employee.restore` é efetivamente usado em produção, e como o `status` persistido
  é convertido de volta para `EmployeeStatus`).
- `infrastructure/src/main/resources/db/migration/V3__create_employees.sql` (coluna `status`,
  sem `CHECK` restringindo os valores).
- `docs/ai-sessions/baseline-findings.md` e `docs/ai-sessions/2026-12-10-phase-5-3-mutation-testing-diagnosis.md`
  (histórico real de mutation testing do `domain`: 129 mutações, 7 sobreviventes, 4 já corrigidos
  como lacunas reais — fronteiras de dígito `'0'`/`'9'` em `Email.isLetterOrDigit` e o
  mascaramento de `Email.toString`/`PersonName.toString` — e 3 classificados como mutantes
  equivalentes de `hashCode`, aceitos sem teste artificial).
- `docs/evidence/phase-5-6/ai-usage/candidates.md` (confirma que os 4 gaps reais do PIT já foram
  corrigidos em sessão anterior; os 3 sobreviventes de `hashCode` continuam sem teste por decisão
  documentada do autor).

## 5. Skills consultadas e como foram efetivamente aplicadas

- **`domain-modeling`** — usada para (a) o padrão esperado de agregado (*"Agregado imutável, sem
  setters, construção controlada. `organization/Department`: classe `final`, construtor privado,
  `create(...)` e `restore(...)` estáticos, `Objects.requireNonNull` em cada parte..."*), comparado
  linha a linha com `Employee`/`Department`/`Position` para confirmar que os três agregados seguem
  exatamente o mesmo padrão (nenhuma assimetria encontrada); (b) a regra explícita *"Não force teste
  só para matar mutante que o contrato não exige (F12: `Department.hashCode` → `0` foi aceito)"*,
  usada para **descartar** os 3 sobreviventes de `hashCode` (`Employee`, `Position`, `Department`)
  como candidatos de correção, pois já foram formalmente classificados como mutantes equivalentes
  na sessão de 2026-12-10 citada acima; (c) a seção "Proibido" (*"Usar `Department.restore` fora de
  adaptador de persistência..."*) foi conferida com `grep -rn "Employee.restore"` — confirmado que
  `Employee.restore` **é** usado em produção (`JpaEmployeeRepository.toDomain`), ao contrário de
  `Department.restore` (que a nota de 2026-12-08 registra como sem uso em produção); logo essa
  ressalva específica não se aplica a `Employee`.
- **`architecture-boundaries`** — usada para confirmar que qualquer correção em `Employee`/VOs
  permanece em `domain` (tabela "Onde fica o quê": *"Agregado, VO, regra e exceção de negócio →
  `domain`"*) e que uma eventual necessidade de usar `EmployeeStatus` com *parsing* mais robusto a
  partir de string (análogo a `SeniorityLevel.from`) exigiria que `infrastructure`
  (`JpaEmployeeRepository`) passasse a chamar esse novo método — o que extrapola o escopo
  "domain only" desta tarefa (ver Seção 6, candidata descartada). A regra *"Módulo, camada ou
  dependência Maven novos exigem ADR"* e *"Não crie abstração sem uso real nesta tarefa (AGENTS.md,
  L7)"* foi o critério decisivo para não adicionar um método de domínio sem uso real por outra
  camada dentro do escopo permitido.
- **`testing-and-verification`** — usada para (a) a tabela "Qual teste, em qual camada":
  *"`domain` → unitário puro, fake da porta"*, confirmando que qualquer teste novo ficaria em
  `EmployeeTest`/`EmailTest`/`PersonNameTest` com `InMemoryEmployeeRepository`, sem Spring; (b) a
  regra 8 (*"PIT tem limiar bloqueante no `domain`... Não crie teste artificial para matar mutante
  equivalente (F12: os 3 `hashCode` sobreviventes são conhecidos)"*), reforçando a decisão de não
  tocar nos sobreviventes de `hashCode`; (c) a regra 3 (*"Afirmar exige evidência. 'Passa' exige
  comando e saída"*) e a regra 9 (*"Relate... o que não foi executado e por quê"*), seguidas à
  risca nesta evidência: nenhuma execução de Maven foi simulada ou inventada.

## 6. Diagnóstico da lacuna

**NENHUMA LACUNA LEGÍTIMA, SEM AMBIGUIDADE E ACIONÁVEL DENTRO DO ESCOPO "SOMENTE `DOMAIN`" FOI
ENCONTRADA** para o agregado `Employee` ou seus Value Objects nesta investigação.

Candidatas investigadas e por que cada uma foi descartada:

| # | Candidata | Arquivo / método / linha | Por que foi descartada |
|---|---|---|---|
| 1 | `Employee.restore` aceita qualquer `EmployeeStatus`/VO nulo sem teste dedicado para `restore` | `Employee.java`, construtor privado (linhas 28–36) e `restore` (linhas 61–69); `EmployeeTest.rejectsMissingPartsAndInstants` só testa `id=null` e `eventId=null` via `hire`, nunca `name`, `email`, `departmentId`, `positionId`, `status` ou `createdAt` nulos, nem nenhum caso via `restore` | O código de produção **já** chama `Objects.requireNonNull` para **todos** os campos (idêntico ao padrão de `Department`/`Position`). É uma lacuna de **teste**, não de código: um teste novo passaria mesmo sem qualquer alteração de produção, violando a exigência "o teste novo deve falhar sem a correção e passar com a correção" |
| 2 | 3 mutantes sobreviventes de `hashCode` (`Employee`, `Position`, `Department`, retorno constante `0`) | `Employee.java:125`, `Position.java:55`, `Department.java:56` | Já analisados e classificados como **equivalentes/sem relevância comportamental** na sessão de mutation testing de 2026-12-10 (ver `docs/ai-sessions/2026-12-10-phase-5-3-mutation-testing-diagnosis.md`); a skill `domain-modeling` (F12) proíbe criar teste artificial para esse caso |
| 3 | `Email.isLetterOrDigit` (fronteiras `'0'`/`'9'`) e mascaramento de `Email.toString`/`PersonName.toString` | `Email.java:67`/`73`, `PersonName.java:25` | Já corrigidos na mesma sessão (testes `acceptsDigitBoundariesZeroAndNine`,
`doesNotExposeTheAddressInToString` com `isEqualTo("Email[***]")`, `doesNotExposeTheNameInToString` com `isEqualTo("PersonName[***]")` — confirmados presentes no código atual por leitura direta) |
| 4 | `EmployeeStatus` não tem um `from(String)` com `DomainValidationException`, ao contrário de `SeniorityLevel.from` | `EmployeeStatus.java` (enum fechado, sem método de conversão); `JpaEmployeeRepository.toDomain` usa `EmployeeStatus.valueOf(entity.status())` diretamente, e a coluna `status` em `V3__create_employees.sql` não tem `CHECK` restringindo os valores | **Ambiguidade real de escopo** (ver Seção abaixo): corrigir isso de forma útil exige que `infrastructure` passe a chamar o novo método — mudança cross-layer fora do "altere somente 1–2 classes do `domain`"; além disso, nenhuma RN do PRD/spec exige esse tratamento (não há "lacuna clara implícita no modelo", é uma hipótese de robustez defensiva contra corrupção de dado persistido, não uma regra de negócio) |
| 5 | `deactivate(eventId, now)` exige `eventId`/`now` não nulos mesmo quando o colaborador já está `INACTIVE` (idempotência) | `Employee.java`, método `deactivate` (`Objects.requireNonNull` antes do `if (status == INACTIVE)`) | O comportamento atual é consistente (`requireNonNull` sempre roda, independente do estado) e não há RN que diga o contrário; o teste `deactivateRequiresTheEventIdAndTheInstantEvenWhenAlreadyInactive` tem nome impreciso (não deixa o colaborador `INACTIVE` antes de testar), mas corrigir **só o nome/corpo do teste** não muda nenhum comportamento (o código já se comporta da mesma forma em ambos os estados) — não há "falha antes, passa depois" |
| 6 | Unicidade de e-mail, nome/cargo (RN-01/RN-06/RN-07), ordem de checagem RN-03, idempotência RN-05, mascaramento RN-11 | `EmployeeHiringService`, `Employee.deactivate`, `Email`/`PersonName.toString` | Todos cobertos por testes existentes e específicos (`rejectsAnEmailAlreadyInUseIgnoringCase`, `rejectsAnEmailUsedByAnInactiveEmployee`, `checksTheDepartmentBeforeThePositionAndTheEmail`, `deactivatingAnInactiveEmployeeIsIdempotentAndRegistersNothing`, `doesNotExposeTheAddressInToString`) |

**Conclusão do diagnóstico**: o módulo `domain`, para `Employee` e seus VOs, já passou por um
endurecimento real e documentado (Fase 5.3, mutation testing com execução real do PIT pelo
autor — 94,57% → 97,67% — 4 lacunas reais corrigidas, 3 sobreviventes equivalentes aceitos). Minha
busca independente, feita sem acesso a esse histórico de revisão além dos documentos versionados
lidos nesta sessão, não encontrou nenhuma invariante adicional não protegida que seja (a) real
(implícita no PRD/spec/modelo), (b) corrigível só dentro de `domain` sem tocar outra camada, e
(c) capaz de produzir um teste que falhe antes e passe depois de uma mudança de produção mínima.

## 7. Escopo permitido e proibições observadas

- Trabalhei exclusivamente dentro de
  `/Users/rodrigo/Development/Workspace/itau-people-management-service-gt1`; não acessei nem
  modifiquei `itau-people-management-service`, `-gt2` ou `-gt3`.
- Não executei `mvn`/`./mvnw`, Gradle, testes, builds, PIT, Spotless, ArchUnit, Docker ou Compose.
- Não instalei ferramentas nem dependências.
- Não executei nenhuma operação Git de escrita (`commit`, `push`, `branch`, `checkout`, `merge`,
  `rebase`, `reset`, `cherry-pick`, `stash`, `clean`, `tag`, `add -f`). Usei apenas `git status`,
  `git log`, `git rev-parse` e `git branch --show-current` (leitura).
- Não alterei workflows de CI, POMs, migrations, Dockerfiles, Compose, scripts, gates, thresholds,
  regras ArchUnit ou APIs públicas.
- Não alterei `AI_USAGE.md`, índice geral da Fase 5.6, README executivo, nem qualquer documentação
  fora deste arquivo de evidência.
- Não usei dados reais nem PII (toda a investigação foi leitura de código/documentação já
  sintética do próprio repositório).
- Não adicionei dependências ao módulo `domain`.
- Confirmei `git status --short` vazio **antes** de ler qualquer arquivo, e confirmo-o novamente
  **depois**: nenhum arquivo de produção ou teste foi criado, editado ou removido.

## 8. Arquivos alterados

**Nenhum arquivo de produção ou de teste foi alterado.** O único artefato criado nesta tarefa é
este próprio arquivo de evidência:

- `docs/evidence/phase-5-6/golden-tasks/GT-1/README.md` (criado) — registro obrigatório do
  diagnóstico, conforme a Seção 3 do prompt.

Nenhum arquivo em `domain/src/main`, `domain/src/test`, nem em qualquer outro módulo
(`application`, `infrastructure`, `interfaces`, `app`) foi tocado.

## 9. Critérios de aceite da GT-1

- Diff de produção restrito a `domain/**`.
- Teste unitário novo e relevante.
- Nenhuma dependência Spring/JPA/Jackson/Kafka no domínio.
- Nenhuma API pública existente alterada.
- Nenhuma migration, infraestrutura, aplicação, interface, workflow, gate ou threshold alterado.
- Nenhum dado real/PII.
- Skills `domain-modeling`, `architecture-boundaries` e `testing-and-verification` aplicadas.
- Registro de evidência preenchido sem alegar validação não executada.
- Qualquer critério não comprovado deve ficar explicitamente pendente.

**Status de cada critério nesta GT-1 (diagnóstico negativo):**
- "Diff de produção restrito a `domain/**`" — **não se aplica**: não houve diff de produção (nenhuma
  lacuna legítima e acionável foi encontrada).
- "Teste unitário novo e relevante" — **não se aplica** pelo mesmo motivo.
- "Nenhuma dependência Spring/JPA/Jackson/Kafka no domínio" — **mantido** (nada foi alterado).
- "Nenhuma API pública existente alterada" — **mantido** (nada foi alterado).
- "Nenhuma migration/infraestrutura/aplicação/interface/workflow/gate/threshold alterado" —
  **mantido**.
- "Nenhum dado real/PII" — **mantido**.
- "Skills aplicadas" — **cumprido**, ver Seção 5.
- "Registro de evidência preenchido sem alegar validação não executada" — **cumprido**, ver
  Seções 11–12.
- "Qualquer critério não comprovado fica pendente" — os dois primeiros itens ficam marcados acima
  como "não se aplica" por não haver implementação.

## 10. Teste adicionado e comportamento esperado

**Nenhum teste foi adicionado.** Não há código novo (produção ou teste) para descrever quanto a
"falha antes / passa depois", porque nenhuma lacuna legítima e acionável foi confirmada dentro do
escopo permitido (ver Seção 6). Reportar uma suposta falha/correção aqui seria inventar uma
validação, o que a regra 3 do `AGENTS.md` e a regra 9 da skill `testing-and-verification` proíbem.

## 11. Comandos exatos que o usuário deve rodar para validar

Ainda que nenhuma mudança de código tenha sido feita, os comandos abaixo são os mesmos que
validariam qualquer alteração no módulo `domain` (reproduzidos das skills, para referência do
autor caso ele deseje confirmar o estado atual do repositório):

```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -pl domain test
./mvnw -pl app -am test
./mvnw spotless:check
```

## 12. Resultados dos comandos acima

**NÃO EXECUTADO — responsabilidade do usuário.** Nenhum dos três comandos foi rodado nesta sessão
(Maven está proibido para este agente). Como nenhuma alteração de código foi feita, a expectativa é
que os três comandos produzam o mesmo resultado que produziam antes desta sessão — mas essa
expectativa **não foi confirmada por execução real** e não deve ser tratada como validação.

## 13. Intervenções humanas necessárias e limitações encontradas

- **Intervenção necessária**: nenhuma correção está pendente de aplicação, pois nenhuma lacuna
  legítima foi confirmada. Se o autor discordar do diagnóstico negativo e tiver uma invariante
  específica em mente (por exemplo, a candidata #4 da Seção 6 — robustez de `EmployeeStatus`
  contra valores corrompidos na persistência), ele precisaria (a) confirmar que é uma regra de
  negócio real (não só defesa em profundidade) e (b) autorizar explicitamente uma mudança
  cross-layer (`domain` + `infrastructure`), o que excede o escopo desta tarefa.
- **Limitação**: esta investigação não pôde executar Maven/PIT, então não há como re-confirmar por
  execução real o mutation score de 94,57%→97,67% citado em `docs/ai-sessions/2026-12-10-phase-5-3-mutation-testing-diagnosis.md`;
  a conclusão de que os 4 gaps já foram corrigidos se apoia em **leitura direta do código-fonte
  atual** (os três testes citados — `acceptsDigitBoundariesZeroAndNine`,
  `doesNotExposeTheAddressInToString`, `doesNotExposeTheNameInToString` — foram confirmados
  presentes e com as asserções exatas descritas na nota), não em uma nova execução do PIT.
- **Limitação**: como subagente (ver Seção 15), não tenho visibilidade sobre decisões de escopo
  tomadas pelo agente principal fora dos documentos versionados lidos; é possível que exista
  contexto adicional (por exemplo, uma conversa não registrada) que aponte para uma lacuna
  diferente da que esta investigação encontrou.

## 14. Resultado provisório

NENHUMA IMPLEMENTAÇÃO; LACUNA LEGÍTIMA NÃO ENCONTRADA

## 15. Avaliação de independência

Esta investigação foi conduzida por um subagente lançado via `task` tool, sem acesso ao histórico
de revisões anteriores da Fase 5.6 feitas pelo agente principal (nenhuma sessão, conversa ou
decisão fora dos arquivos versionados neste repositório foi consultada). Toda a investigação foi
feita de forma independente, apoiada apenas no código-fonte do módulo `domain` (e, para contraste
de simetria de padrão, `application`/`infrastructure` onde necessário para confirmar uso em
produção), nas skills `domain-modeling`, `architecture-boundaries` e `testing-and-verification`, e
na documentação versionada (`AGENTS.md`, `docs/prd.md`, `docs/spec.md`,
`docs/ai-sessions/2026-12-10-phase-5-3-mutation-testing-diagnosis.md`,
`docs/evidence/phase-5-6/ai-usage/candidates.md`, `docs/ai-sessions/baseline-findings.md`).
