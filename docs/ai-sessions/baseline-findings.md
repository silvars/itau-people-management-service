# Achados do baseline `Department` (Fase 2, sem skills)

> **Não são skills.** Este documento apenas registra o que foi observado. Nenhuma skill foi criada ou aplicada; elas só serão desenhadas na Fase 3, **depois** da revisão do autor sobre este baseline.
> Seção A: observado pelo próprio agente durante a execução (fatos). Seção B: **revisão humana — pendente**. Seção C: limites. Seção D: hipóteses ainda **não validadas**.

## A. Observado pelo agente durante a construção (fatos)

| # | O que aconteceu | Como foi detectado | Correção | Classe |
|---|---|---|---|---|
| F1 | Arquivos de teste do domínio foram gravados em `src/main` porque um `cd` relativo falhou no mesmo comando | Listagem `find` após o erro do `cd` | Arquivos movidos para `src/test` | Processo do agente (shell) |
| F2 | `mkdir -p …/{config}` (chaves com um só item não expandem) criou um diretório literal `{config}` | A gravação do arquivo seguinte falhou ("No such file") | Diretório corrigido, arquivo recriado | Processo do agente (shell) |
| F3 | `DepartmentView.from(...)` ficou *package-private* mas é usado por outro pacote (`usecase`) | Revisão logo após escrever, antes da 1ª compilação | Tornado `public` | Erro de código (visibilidade) |
| F4 | A mensagem do enforcer exibia "JDK atual: 21" ao rodar com Java 17 (`${java.version}` é propriedade do projeto, não do JDK em uso) | **Teste negativo** com JDK 17 | Removida a interpolação enganosa | Erro de configuração (informação errada) |
| F5 | Subida da aplicação emitia avisos `BeanPostProcessorChecker` (DataSource/Flyway "not eligible for auto-proxying") porque os advisors injetavam o `PlatformTransactionManager` de forma antecipada | **Inspeção do log** no smoke test (os testes automatizados estavam verdes) | `@Lazy` no gerenciador; subida com 0 avisos; registrado na ADR-0015 | Erro de design da config. de infra |
| F6 | Respostas de erro não traziam `instance`, contrariando a ADR-0009 ("`instance` = caminho") | Smoke test com `curl` comparando com a spec | `setInstance(...)` + asserções nos ITs | Desvio entre spec e código |
| F7 | Getters da entidade JPA sem uso e o *handler* de erro 500 sem teste | **Relatório JaCoCo** (lacunas de cobertura) | Getters removidos (código especulativo); teste do 500 adicionado | Código morto / lacuna de teste |
| F8 | `mvn install -DskipTests` gravou artefatos do projeto no `~/.m2` (efeito colateral fora do repositório) | Revisão do que foi executado | Diretório removido; documentado em [development-environment §4](../engineering/development-environment.md) | Efeito colateral de ambiente |
| F9 | A spec/ADR-0002 previa `V1` com `departments` **e** `positions`; criar `positions` sem uso violaria "migration quando a tabela é usada" e imutabilidade | Ao escrever a `V1` | `V1` só com `departments`; numeração seguinte avançou (V2 positions … V5) — ajustado na SPEC §6.1 | Ajuste de spec |
| F10 | O Hibernate 7 espera `timestamp with time zone` para `Instant`; a SPEC dizia `timestamp` | Ao escrever a migration (decisão antecipada, **não** como falha de `validate`) | Colunas `timestamptz`; SPEC §6.1 atualizada | Ajuste de spec |
| F11 | `Maven` não impede `interfaces → domain`: `application` declara `domain` como dependência `compile`, e a dependência é **transitiva** para `interfaces` (confirmado com `dependency:tree`) | `dependency:tree -pl interfaces` | Não corrigido: a ADR-0003 já atribui isso ao **ArchUnit** (Fase 3). Hoje depende de revisão | Limite da salvaguarda (S1) |
| F12 | PIT: 1 mutante sobrevivente — `Department.hashCode` substituído por `0` continua cumprindo o contrato `equals/hashCode` e passa nos testes | Relatório PIT | **Não corrigido** (mutante equivalente em termos de contrato); registrado para decisão humana | Lacuna medida |

### Observações positivas verificadas (para não superestimar nem subestimar)
- A 1ª execução completa de `./mvnw clean verify` passou (47/47). Para não confiar só nisso: **mutação manual** do advisor derrubou 2 testes (eficácia comprovada) e testes negativos do enforcer falharam como esperado.
- `application` e `domain` compilam e testam sem nenhuma dependência de Spring/Jakarta; `bannedDependencies` torna isso verificável pelo build.

### A.2 Achados da Fase 2b (execução local) — ver [sessão 2b](2026-12-08-phase-2b-local-run.md)

| # | O que aconteceu | Detecção | Correção |
|---|---|---|---|
| G1 | `smoke.sh` quebrava no macOS (bash 3.2): chaves expandidas em aspas aninhadas dentro de `$( )` truncavam o JSON | `FAIL` no smoke + `bash -x` | Script sem aninhamento; portabilidade bash 3.2 exigida na ADR-0016 |
| G2 | Aviso informativo do springdoc na subida | log do compose | Não corrigido; documentado |

## B. Revisão humana do código — **pendente**

Preencher pelo autor após revisar o baseline. **Não preenchido pelo agente.**

| # | Achado do autor | Severidade | Onde | Decisão |
|---|---|---|---|---|
| — | *(aguardando revisão)* | | | |

## C. Limites desta evidência

- **Mesma sessão e mesmo agente** das fases de planejamento: o baseline tem contexto privilegiado (ver [sessão](2026-12-08-phase-2-baseline.md) §Confundidores).
- **Não medidos nesta fase:** violações de ArchUnit (não existe ainda), formatação Spotless (não existe ainda), número de correções humanas (revisão pendente), tempo preciso (estimativa ~30 min por relógio, incluindo documentação).
- O escopo é pequeno (1 agregado, 1 caso de uso, sem eventos): problemas de modelagem de `Employee` e de outbox **ainda não** foram exercitados.

## D. Questões de design abertas (para o autor decidir antes de generalizar)

Estas **não** foram resolvidas; são consequências reais do baseline:

1. **Tradução de erros de domínio até a API.** `interfaces` não pode importar `domain`; por isso o caso de uso captura `DomainValidationException` e relança `InvalidRequestException` (application). Funciona para `Department` (1 caso de uso), mas **repete-se em todo caso de uso**. Opções: (a) manter a tradução no caso de uso; (b) um tradutor compartilhado em `application`; (c) permitir que `interfaces` dependa **somente** de `domain.shared.DomainException` (exceção explícita no ArchUnit). Decisão necessária antes da Fase 4.
2. **Unicidade no caso de uso vs. serviço de domínio.** Para `Department` a verificação "nome/centro de custo já existem" está no caso de uso (não há regra cruzando agregados). Para `Employee` a spec prevê `EmployeeHiringService`. Confirmar que a distinção é a desejada.
3. **Validação só no domínio (sem Bean Validation no DTO)** — escolha deliberada para ter uma única fonte de regra; custo: erros de forma (ex.: tipo errado) e de regra saem por caminhos diferentes (`MALFORMED_REQUEST` vs `VALIDATION_ERROR`).
4. **`Department.restore` e `DepartmentView.from(Department)`** existem sem uso em produção ainda (usados em teste / caminho de leitura futuro): manter ou remover até haver `GET`?

## E. Hipóteses para a Fase 3 (**não validadas; só entram em skill se a revisão humana as confirmar**)

Apenas como insumo de discussão, a partir da Seção A: (i) agentes em shell novo precisam de `JAVA_HOME` explícito; (ii) smoke test com inspeção de log pega o que testes verdes não pegam (F5/F6); (iii) relatórios de cobertura/mutação expõem código especulativo (F7/F12); (iv) o que o Maven não impede (F11) precisa de teste de arquitetura. **Nenhuma destas é uma skill nem foi aplicada.**
