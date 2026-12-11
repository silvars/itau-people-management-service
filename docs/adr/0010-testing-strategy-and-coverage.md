# ADR-0010 — Estratégia de testes e cobertura

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RNF-05, KIT-06

## Contexto
O desafio exige testes unitários (alta cobertura em domínio e aplicação), integração com banco real, testes de eventos (publicação e consumo) e sugere ≥80% de cobertura. O projeto parte do princípio de que agentes geram testes — **testes escritos pelo mesmo agente que escreveu o código tendem a confirmar o código, não a especificação**.

## Decisão
1. Pirâmide em [spec §11](../spec.md). Aplicação testada com **fakes em memória** das portas (comportamento) e não com mocks de interação (implementação).
2. **Testcontainers** (PostgreSQL e Kafka) para integração; sem H2 em ITs de persistência. **Mensageria: a suíte de correção roda sobre Kafka e PostgreSQL reais**; o adaptador em processo não a substitui (ADR-0007).
3. **JaCoCo — escopo, gates e exclusões definidos separadamente**:

   | Gate | Escopo medido | Métrica | Limite | Medido por | Bloqueia? |
   |---|---|---|---|---|---|
   | G1 | módulo `domain` | linhas / ramos | **≥ 90% / ≥ 80%** | **somente** testes unitários do próprio módulo | Sim (a partir do fim da Fase 3) |
   | G2 | módulo `application` | linhas / ramos | **≥ 90% / ≥ 80%** | **somente** testes unitários do próprio módulo (com fakes) | Sim (idem) |
   | G3 | agregado de todos os módulos (unit + integração) | linhas | **≥ 80%** (requisito do desafio) | relatório agregado em `app` | Sim |
   | — | `infrastructure` e `interfaces` | — | sem gate por módulo | contam para G3, exercitados por ITs | Não |

   - G1/G2 usam apenas testes do módulo para que **testes de integração não inflem** a cobertura do núcleo.
   - **Exclusões** (lista fechada; qualquer mudança exige alteração desta ADR): classe `PeopleApplication`, classes `@Configuration` sem lógica, código gerado. **Nenhuma exclusão em `domain` nem `application`.** Records/DTOs **não** são excluídos (JaCoCo já filtra o código gerado de records).
   - Fase 2 apenas **mede e reporta** (sem gate); os gates passam a bloquear no fim da Fase 3. Se o baseline não atingir os limites, corrigem-se os **testes**, não os limites.
4. **Mutation testing (PIT) — somente módulo `domain`**, verificação independente da qualidade dos testes gerados por agente. **Política**: (i) Fases 2–4: executado no CI como relatório **não bloqueante** (artefato publicado); (ii) Fase 5: com o *mutation score* real medido, define-se um limiar **bloqueante apenas para o `domain`** (alvo inicial 70%, ajustável com base nos dados); (iii) **mutation testing de `application`, `infrastructure` ou da aplicação inteira não é bloqueio inicial** e só entra por nova ADR. Validado no spike (PIT 1.30.2 + `pitest-junit5-plugin` 1.2.3 com JUnit 6; achou um mutante sobrevivente real).
5. Testes de **propriedade de arquitetura** (ArchUnit) tratados como testes.
6. Dados de teste **sintéticos**, construídos por *builders* (ex.: `anEmployee()`), sem fixtures copiadas de qualquer fonte real.
7. Nomes de teste descrevem comportamento (`inactivatingTwice_doesNotEmitSecondEvent`).

## Alternativas consideradas
- Somente cobertura de linha: facilmente "enganável"; PIT mede se asserções detectam defeitos.
- Mocks em todo lugar (Mockito): frágeis a refatoração; fakes dão confiança de comportamento.
- H2 para tudo: rápido, mas não valida `SKIP LOCKED`/constraints do PostgreSQL.

## Consequências
- (+) Cobertura é piso, não prova; PIT e ITs ancoram a confiança.
- (−) CI mais lento (Testcontainers + PIT) → jobs paralelos; PIT apenas em `domain`.
- *(Acréscimo, 2026-12-10, Fase 5.6 — o texto original da política (i)–(ii) acima permanece como histórico)*: o limiar bloqueante foi definido em **90%** (`mutationThreshold` em `domain/pom.xml`; score medido 94,57% → 97,67% após os testes da 5.3) e o job `mutation` do CI o aplica desde a Fase 5.4; o "alvo inicial 70%" foi superado pela medição. Status da ADR continua `Proposta`.
- **Não garante**: que a spec esteja certa (revisão humana dos testes de regra de negócio).

## Proteção e skills
Gates JaCoCo/PIT no build/CI. Skill: `testing-and-verification`.
