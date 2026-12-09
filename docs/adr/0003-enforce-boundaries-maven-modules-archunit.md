# ADR-0003 — Impor fronteiras com módulos Maven + ArchUnit

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RNF-02, KIT-06

## Contexto
Regras de arquitetura escritas em prosa (ou em skills) não impedem violações; agentes e pessoas erram. É preciso que o **build** falhe.

## Decisão
Dois mecanismos complementares:
1. **Módulos Maven por camada** (`domain`, `application`, `infrastructure`, `interfaces`, `app`) com o grafo de dependências do [spec §2.1](../spec.md). `domain` **não declara** nenhuma dependência além de testes e `application` declara somente `domain` (nenhum Spring — [ADR-0015](0015-transaction-boundary-without-spring-in-application.md)); `maven-enforcer` (`bannedDependencies`, `dependencyConvergence`, Java `[21,22)`) complementa. Violar = erro de compilação (o tipo nem existe no classpath).
2. **ArchUnit** (módulo `app`, vê todas as camadas) para o que o classpath não impede: ciclos entre módulos de negócio, `application` sem `org.springframework`/`jakarta` e regras de caso de uso (marcadores, sem dependência entre casos de uso — [ADR-0015](0015-transaction-boundary-without-spring-in-application.md)), `@Transactional` fora de `infrastructure`, entidades JPA fora de `infrastructure`, controllers usando repositórios, nomenclatura de portas, `employee` ↔ `organization` unidirecional.

## Alternativas consideradas
- Módulo único + só ArchUnit: mais simples, mas o erro só aparece em teste e `import` de Spring no domínio compila.
- Java Platform Module System: pesado e pouco idiomático com Spring.
- Spring Modulith: ótimo para módulos de negócio, mas não cobre camadas hexagonais; pode ser avaliado depois (nova ADR).

## Consequências
- (+) Violação do requisito "domínio sem framework" é **impossível de compilar**.
- (−) Mais POMs; builds ligeiramente mais lentos; agentes precisam saber em qual módulo criar cada classe (skill `architecture-boundaries`).
- **Não garante**: lógica de negócio vazando para controllers sem importar nada proibido; qualidade do modelo de domínio (isso é revisão humana + mutation testing).

## Proteção e skills
É a própria salvaguarda. Evolução: cada nova regra nasce de um erro real e vira teste ArchUnit **antes** de virar texto em skill. Skill: `architecture-boundaries`.
