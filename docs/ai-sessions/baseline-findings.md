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

## B. Revisão humana do código

> **Texto original (registrado na Fase 2, preservado):** *"Preencher pelo autor após revisar o baseline. **Não preenchido pelo agente.**"* A tabela original continha apenas a linha "(aguardando revisão)".
>
> **Atualização posterior — revisão do baseline (2026-12-08).** Esta seção foi preenchida **depois** da execução do experimento. Ela **não altera** a Seção A nem os resultados originais (47 testes, cobertura, PIT 21/22, achados F1–F12), que permanecem como foram registrados. As avaliações abaixo foram **propostas pelo agente** com base em verificação reproduzível (busca de referências, testes, PIT) e **aprovadas pelo autor** ("Aprovado. Pode seguir com todos os pontos da revisão do baseline"). O registro **não** afirma que o autor tenha lido o código linha a linha; as correções de direção dele estão em §B.3.

### B.1 Avaliação dos achados F1–F12

| # | Avaliação | Justificativa (verificável) | Situação |
|---|---|---|---|
| F1 | Falha de **processo** do agente; sem efeito no repositório | Arquivos movidos antes do primeiro build; nenhum commit os contém no lugar errado | Encerrado |
| F2 | Falha de **processo** do agente; sem efeito no repositório | Diretório `{config}` removido antes do primeiro commit | Encerrado |
| F3 | Válido (erro de visibilidade, baixo impacto) | Capturado em revisão antes de compilar. **Errata de §D.4:** `DepartmentView.from` **é usado** em `CreateDepartment.java:60` (ver §B.2) | Encerrado |
| F4 | Válido e **relevante** (informação enganosa para quem tem Java 17 como padrão) | Reproduzido por teste negativo com JDK 17; corrigido; o build agora imprime só a instrução | Encerrado |
| F5 | Válido e **relevante** (erro de configuração que testes verdes não revelam) | Avisos `BeanPostProcessorChecker` eliminados com `@Lazy` (0 avisos na subida, conferido no log) | Encerrado; registrado na ADR-0015 |
| F6 | Válido (desvio spec ↔ código) | `instance` implementado e coberto por asserções em `DepartmentApiIT`/`UnexpectedErrorIT` | Encerrado |
| F7 | Válido, **com ressalva de evidência** | A afirmação "getters sem uso" veio do relatório JaCoCo (4 linhas não cobertas) e **não** de busca de referências; os getters foram removidos antes do primeiro commit, então **não é reverificável** por busca no código atual. A busca atual não encontra código morto em `domain`/`application`/`infrastructure` além de `Department.restore` (§B.2) | Encerrado, ressalva registrada |
| F8 | Válido (efeito colateral de ambiente) | Diretório removido; documentado em `development-environment.md` §4 | Encerrado |
| F9 | Informativo; decisão correta | Migrations imutáveis: `V1` só com `departments`; SPEC §6.1 atualizada | Encerrado |
| F10 | Informativo; decisão correta | `timestamptz` é o mapeamento esperado de `Instant` com `ddl-auto=validate` (verde em PostgreSQL e H2) | Encerrado |
| F11 | Válido e **estrutural** | `dependency:tree` mostra `domain` transitivo em `interfaces`. Verificado por busca: **nenhum** import de `domain` em `interfaces/src` hoje. O Maven não impede; a regra ArchUnit entra na Fase 3 | **Aberto até a Fase 3** (mitigado por busca e ADR-0017) |
| F12 | **Mutante aceito como válido** — ver §B.4 | `hashCode()` → `0` não viola o contrato de `Object.hashCode` | Aceito; sem teste artificial |

Achado **posterior ao baseline**, fora da Seção A: o gate do SonarCloud reprovou a Fase 2/2b por senha literal no `docker-compose.yml` (S2068); detalhado em `AI_USAGE.md` O-18. Não faz parte do experimento original.

### B.2 Busca de referências (revisão das afirmações "sem uso")

Método: para cada método e construtor declarado em código de produção, contagem de referências em produção e em testes (busca textual, 2026-12-08), mais `grep` exato dos casos suspeitos.

| Afirmação do baseline | Resultado da busca | Conclusão |
|---|---|---|
| §D.4: "`DepartmentView.from(Department)` existe **sem uso em produção**" | **Usado** em `application/.../CreateDepartment.java:60` (`return DepartmentView.from(department)`) | **Afirmação incorreta** (errata abaixo) |
| §D.4: "`Department.restore` existe sem uso em produção" | 0 usos em produção; 1 em teste (`DepartmentTest.java:43`) | **Correta** |
| F7: getters da entidade JPA sem uso | Não reverificável (removidos antes do commit); sem getters hoje | Registrado com ressalva |
| Demais membros com 0 referências | Pontos de entrada de framework (handlers `@ExceptionHandler`, `@Bean`, controllers, construtores injetados, `main`): sem chamada explícita por desenho | Sem achado |

Decisão sobre `Department.restore` (proposta do agente, **ainda não decidida pelo autor**): mantido por ora, por ser o complemento natural da persistência (reconstituir agregado) e ter teste; **reavaliar na Fase 4**: se nenhum caminho de leitura o usar, remover.

### B.3 Direção do autor nesta revisão (registrada como recebida)

| # | O que o autor determinou | Efeito |
|---|---|---|
| 1 | Corrigir o apontamento sobre `DepartmentView.from()` e revisar outras afirmações de "não usado" com busca de referências | §B.2 e errata em §D.4 |
| 2 | Responsabilidade por camada na tradução de erros (Domain lança; Application traduz; Interfaces converte; Interfaces não depende de Domain; inesperado → 500 sem detalhes) | [ADR-0017](../adr/0017-error-translation-by-layer.md), refatoração do código (§D.1, §D.2) |
| 3 | Manter o mutante de `hashCode` se não violar o contrato; **não** criar testes artificiais | §B.4 |
| 4 | Não iniciar a Fase 3; não criar nem aplicar skills | Nada de Fase 3 foi feito |

### B.4 Mutante sobrevivente de `Department.hashCode` (F12)

- **Mutação:** `hashCode()` passa a retornar `0` (`return id.hashCode();` → `return 0;`).
- **Contrato (`Object.hashCode`):** objetos *iguais* devem ter o mesmo hash; objetos *diferentes* **podem** ter o mesmo hash. Um `hashCode` constante cumpre o contrato; só degrada o desempenho de coleções hash (colisão total).
- **Verificação:** o teste existente (`DepartmentTest.equalityIsByIdentity`) já afirma a parte exigida do contrato (`hasSameHashCodeAs` para iguais) e **passa** com a mutação — por isso o mutante sobrevive. Exigir hashes distintos testaria uma propriedade que o contrato não impõe.
- **Decisão:** **aceito como justificativa válida**; nenhum teste artificial criado. Reexecução do PIT após a revisão (§B.5): o mesmo e único sobrevivente.

### B.5 Resultados após a revisão (medição **posterior**, não substitui a original)

| Medição | Baseline original (Fase 2, preservado) | Após a revisão |
|---|---|---|
| Testes unitários `domain` / `application` | 20 / 5 | 24 / 11 (+ `interfaces`: 3) |
| PIT (`domain`) | 22 mutantes, 21 mortos (95,5%) | 24 mutantes, 23 mortos (95,8%); mesmo sobrevivente |
| Suíte completa (`./mvnw clean verify`) | 47 testes | **66 testes**, 0 falhas |
| Cobertura agregada (unit + IT) | 99,5% (187/188 linhas) | 99,5% (210/211 linhas) |
| Clean start | clone de repositório temporário (6 min 29 s) | **repositório real** `main@b33eb28`: OK; commit da revisão `08bad75`: OK ([sessão da revisão](2026-12-08-baseline-review.md)) |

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

> **Errata (revisão posterior, 2026-12-08):** a afirmação é **incorreta para `DepartmentView.from`**, usado em `CreateDepartment.java:60`; é correta para `Department.restore`. O texto acima foi mantido como foi escrito originalmente. Ver §B.2.

### D.R Resolução das questões de design (revisão posterior, 2026-12-08)

Os itens acima **permanecem como foram escritos**; abaixo, o que foi decidido depois.

| # | Questão | Resolução | Onde |
|---|---|---|---|
| 1 | Tradução de erros de domínio até a API | Decisão do autor: Domain lança, Application traduz, Interfaces converte, Interfaces não depende de Domain, inesperado → 500 sem detalhes. **Implementada** (refatoração + testes) | [ADR-0017](../adr/0017-error-translation-by-layer.md), [SPEC §5.3](../spec.md) |
| 2 | Unicidade no caso de uso vs. serviço de domínio | Consequência da decisão 1: a unicidade passou a ser **regra de domínio**, num **serviço de domínio** (`DepartmentRegistrationService`), com exceções de domínio; mesmo padrão do `EmployeeHiringService` | ADR-0017, SPEC §4.3 |
| 3 | Validação só no domínio (sem Bean Validation) | **Sem alteração**: permanece a decisão do baseline (ADR-0017, regra 5); nenhuma objeção recebida | ADR-0017 |
| 4 | `restore` / `from` | `from` é usado (errata); `restore` mantido, **reavaliar na Fase 4** (proposta do agente, não decidida) | §B.2 |

## E. Hipóteses para a Fase 3 (**não validadas; só entram em skill se a revisão humana as confirmar**)

Apenas como insumo de discussão, a partir da Seção A: (i) agentes em shell novo precisam de `JAVA_HOME` explícito; (ii) smoke test com inspeção de log pega o que testes verdes não pegam (F5/F6); (iii) relatórios de cobertura/mutação expõem código especulativo (F7/F12); (iv) o que o Maven não impede (F11) precisa de teste de arquitetura. **Nenhuma destas é uma skill nem foi aplicada.**

## F. Status de encerramento (2026-12-08, posterior)

Fase 2 **tecnicamente encerrada e aprovada pelo autor**, após a revisão (§B) e o clean start validado por ele no GitHub. Os resultados originais da Seção A e do baseline (47 testes, cobertura 99,5%, PIT 21/22) **permanecem como foram registrados**. Pendências que seguem para a Fase 3/4: regra ArchUnit "interfaces sem domain" (F11), reavaliar `Department.restore` (Fase 4).
