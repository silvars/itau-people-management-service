# AGENT_EXECUTION.md
## Plano mestre de execução — People Management Service

## 1. Objetivo

Construir uma solução backend completa para o desafio técnico de Engenheiro de Software Sênior, utilizando Java e Spring Boot.

O projeto deve demonstrar:

- Engenharia de software sênior, não apenas geração de código.
- DDD real, Clean/Hexagonal Architecture e SOLID.
- Domínio independente de frameworks.
- Mensageria assíncrona resiliente.
- Testes automatizados e validações independentes.
- Documentação arquitetural e decisões técnicas.
- Um Agent Engineering Kit reutilizável, testado e evoluído durante a construção do próprio sistema.
- Capacidade de outra pessoa ou agente evoluir o projeto sem depender do autor original.

**O Agent Engineering Kit é parte obrigatória da entrega e tem o mesmo nível de importância que o software.**

Não considere o projeto concluído enquanto todos os requisitos do software, do kit, das evidências e da documentação estiverem atendidos.

## 2. Fonte de verdade

Antes de implementar:

1. Leia integralmente o desafio original:
   https://gist.github.com/soamazyng/077201ba7c10a549f37419d308dbb0a2
2. Leia este documento.
3. Leia `docs/prd.md` e `docs/spec.md`, quando criados.
4. Leia todas as ADRs.
5. Leia as skills aplicáveis antes de modificar código.
6. Identifique conflitos entre documentos e requisitos originais.

Em caso de conflito, o desafio original prevalece. Registre a divergência e proponha correção antes de continuar.

Não invente requisitos do desafio nem declare como cumprido algo que não foi verificado.

## 3. Decisões técnicas já estabelecidas

Utilize as seguintes decisões como baseline:

| Tema | Decisão |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot |
| Build | Maven |
| Banco | PostgreSQL |
| Persistência | Spring Data JPA |
| Migrações | Flyway |
| Arquitetura | Hexagonal + DDD |
| Estilo de aplicação | Modular monolith |
| Mensageria | Apache Kafka |
| Consistência | Transactional Outbox |
| Testes de integração | Testcontainers |
| Documentação API | OpenAPI / Swagger |
| Containerização | Docker + Docker Compose |
| CI | GitHub Actions |
| Agente principal | Claude Code |

Não introduza microserviços, frameworks ou tecnologias adicionais sem justificar a necessidade em uma ADR.

## 4. Requisitos funcionais

O serviço deve gerenciar:

### Employee
- id
- name
- email
- departmentId
- positionId
- createdAt
- status

### Department
- id
- name
- costCenterCode

### Position
- id
- title
- level

Endpoints obrigatórios:

- `GET /employees`
- `POST /employees`
- `DELETE /employees/{id}`
- `GET /employees/search?department=RH`
- `POST /departments`
- `POST /positions`

Requisitos adicionais:

- Cadastro de colaborador.
- Inativação de colaborador.
- Consulta e busca por departamento.
- Validação de regras de negócio.
- Registro de histórico de alterações.
- Publicação de eventos assíncronos.

Eventos obrigatórios:

- `EmployeeCreatedEvent`
- `EmployeeStatusChangedEvent`

Os eventos devem ser persistidos e publicados de maneira confiável por meio de Transactional Outbox.

O consumidor interno deve registrar logs estruturados e atualizar o histórico de alterações.

## 5. Arquitetura

Adote arquitetura hexagonal com separação clara entre:

- `domain`
- `application`
- `infrastructure`
- `interfaces`

O domínio não pode depender de Spring, JPA, Kafka ou qualquer framework de infraestrutura.

Utilize:

- Entidades ricas.
- Value Objects quando justificáveis.
- Agregados e invariantes explícitos.
- Domain Services somente quando a regra não pertencer naturalmente a uma entidade.
- Ports and Adapters.
- Casos de uso explícitos.
- Dependências apontando para dentro.

Não crie abstrações artificiais apenas para aumentar o número de classes.

Documente a arquitetura com diagramas e exemplos de fluxo.

## 6. Agent Engineering Kit — obrigatório

O kit deve ser criado dentro do repositório e utilizado durante a implementação.

Não entregue apenas uma coleção de instruções genéricas.

Cada skill deve ser específica do projeto e capaz de orientar uma tarefa real de engenharia.

Para cada skill, documente:

1. Nome e responsabilidade.
2. Problema que resolve.
3. Por que ela existe.
4. Por que esse recorte foi escolhido.
5. Por que não foi combinada ou dividida de outra maneira.
6. Entradas e contexto necessários.
7. Procedimento de execução.
8. Restrições e comportamentos proibidos.
9. Artefatos ou código que pode produzir.
10. Critérios de qualidade.
11. Como verificar o resultado.
12. Relação com outras skills.
13. ADRs e padrões arquiteturais relacionados.
14. Como deve evoluir quando o sistema ou os padrões mudarem.

### Skills a avaliar

Avalie inicialmente as seguintes responsabilidades. A lista não é definitiva: confirme, ajuste ou descarte cada uma com justificativa.

- architecture-boundaries
- domain-modeling
- application-use-cases
- persistence-and-migrations
- event-driven-outbox
- api-contract
- testing-and-verification
- secure-data-handling

Não crie skills redundantes. Se duas responsabilidades forem inseparáveis na prática, justifique sua combinação.

Também documente as skills consideradas e não criadas, explicando o motivo.

### Organização sugerida

Use o formato nativo de skills do Claude Code:

`.claude/skills/<skill-name>/SKILL.md`

Crie também:

- `.claude/CLAUDE.md` ou arquivo de instruções equivalente, conforme o mecanismo vigente do Claude Code.
- Configuração de permissões do agente.
- Documentação do kit.
- Exemplos de uso.
- Checklist para criação e evolução de skills.

Valide a estrutura com a documentação atual do Claude Code antes de concluir.

## 7. Prova real de uso das skills

O kit deve ser utilizado para construir partes relevantes do próprio sistema.

O processo deve incluir:

1. Uma implementação inicial controlada antes da criação da skill correspondente.
2. Registro dos problemas reais encontrados.
3. Criação da primeira versão da skill.
4. Nova execução ou correção orientada pela skill.
5. Comparação entre o resultado inicial e o resultado posterior.
6. Registro das alterações feitas na skill e do motivo.

Guarde evidências em:

`docs/ai-sessions/`

As evidências podem incluir:

- Sessões exportadas e sanitizadas.
- Commits relacionados.
- PRs, quando houver.
- Descrição da tarefa.
- Skill utilizada.
- Resultado obtido.
- Problemas identificados.
- Intervenções humanas.
- Aprendizados e evolução da skill.

Nunca invente sessões, commits, PRs, resultados ou intervenções.

Se uma sessão não puder ser exportada, registre honestamente o que aconteceu e utilize evidências alternativas verificáveis.

## 8. Salvaguardas automáticas

Skills orientam o agente, mas não substituem controles técnicos.

Implemente mecanismos automáticos para detectar ou impedir violações de arquitetura e qualidade.

Avalie e implemente, quando justificável:

- ArchUnit para dependências arquiteturais.
- Testes unitários de domínio.
- Testes de integração com PostgreSQL via Testcontainers.
- Testes de persistência e migrations.
- Testes de publicação, consumo e idempotência de eventos.
- Validação do Transactional Outbox.
- JaCoCo com cobertura mínima de 80%, conforme o desafio.
- Checkstyle ou Spotless.
- Verificação de dependências vulneráveis.
- Secret scanning.
- Flyway validation.
- Pipeline CI com etapas obrigatórias.

Documente em uma ADR ou documento de engenharia:

- Qual padrão cada salvaguarda protege.
- Qual violação ela detecta.
- Por que foi escolhida.
- O que ela não consegue garantir.
- Como deve evoluir.

As verificações devem ser executáveis localmente e no CI.

## 9. Segurança e permissões do agente

O agente deve operar com o menor privilégio necessário.

Permitido:

- Ler e editar arquivos do repositório.
- Criar documentação e skills.
- Executar build e testes locais.
- Executar Docker Compose local.
- Criar commits locais, quando solicitado ou autorizado.
- Consultar documentação pública.

Proibido sem autorização explícita:

- Acessar sistemas corporativos ou de produção.
- Utilizar dados reais de colaboradores, clientes ou funcionários.
- Acessar credenciais, tokens ou segredos.
- Fazer deploy em ambientes externos.
- Publicar ou enviar dados do projeto para serviços externos.
- Executar comandos destrutivos fora do repositório.
- Fazer merge ou publicar releases sem revisão humana.

Nunca envie ao modelo:

- CPF ou documentos pessoais reais.
- Dados bancários, contas ou transações.
- Dados pessoais identificáveis.
- Logs ou dumps de produção contendo dados sensíveis.
- Senhas, tokens, chaves privadas ou credenciais.
- Informações confidenciais do banco que não sejam necessárias ao desafio.

Utilize exclusivamente dados sintéticos.

Documente essas regras na skill de segurança e na configuração do agente.

## 10. AI_USAGE.md — diário real de engenharia

Crie `AI_USAGE.md` desde o início, utilizando exatamente a estrutura exigida pelo desafio:

1. Setup
2. Divisão do trabalho
3. Decisões
4. Intervenções — mínimo de cinco
5. Evolução das skills
6. Prompts e skills
7. Verificação
8. O que eu não deleguei, e por quê
9. Números
10. O que eu faria diferente

O diário deve ser atualizado durante o desenvolvimento.

Não invente:

- Intervenções.
- Prompts utilizados.
- Decisões tomadas.
- Custos ou tokens.
- Percentual de código gerado.
- Sessões ou commits.

Quando uma informação não estiver disponível, registre como estimativa ou desconhecida.

## 11. Documentação obrigatória

Crie e mantenha:

- `README.md`
- `docs/prd.md`
- `docs/spec.md`
- `docs/adr/`
- `docs/architecture/`
- `docs/engineering/`
- `docs/ai-sessions/`
- `AI_USAGE.md`

O README deve explicar:

- Arquitetura.
- Build e testes.
- Execução local.
- Execução com Docker.
- Banco utilizado por padrão.
- Exemplos de chamadas da API.
- Link do Swagger.
- Funcionamento da mensageria.
- Localização do Agent Engineering Kit.
- Como utilizar e evoluir as skills.
- Link para AI_USAGE.md.

## 12. Processo de execução

Não implemente tudo em uma única geração.

Trabalhe em fases, mantendo o projeto compilável e verificável.

### Fase 0 — Inspeção e planejamento
- Ler o desafio original.
- Inspecionar o repositório.
- Confirmar requisitos e decisões.
- Identificar riscos e lacunas.
- Propor estrutura de arquivos e plano de execução.

### Fase 1 — Especificação
- Criar PRD.
- Criar SPEC.
- Criar ADRs iniciais.
- Definir arquitetura, módulos, domínio e contratos.
- Definir estratégia de testes e salvaguardas.

### Fase 2 — Baseline sem skills
- Implementar uma pequena parte representativa do domínio.
- Registrar sessão e commit.
- Identificar falhas ou padrões inconsistentes.
- Não fabricar problemas: registrar apenas o que realmente ocorreu.

### Fase 3 — Criação do kit
- Criar skills com base nas necessidades observadas.
- Documentar escopo, conexões e evolução.
- Configurar o agente.
- Definir permissões e segurança.

### Fase 4 — Implementação guiada pelo kit
- Implementar os módulos restantes.
- Utilizar skills aplicáveis.
- Registrar sessões, decisões e intervenções.
- Revisar cada resultado com critérios independentes.

### Fase 5 — Salvaguardas
- Implementar testes arquiteturais.
- Implementar CI.
- Implementar verificações de qualidade e segurança.
- Demonstrar que as regras são detectadas automaticamente.

### Fase 6 — Validação final
- Executar build limpo.
- Executar todos os testes.
- Validar cobertura.
- Validar migrations.
- Validar Docker Compose.
- Validar Swagger.
- Validar eventos e Outbox.
- Revisar documentação.
- Verificar cada requisito do desafio com evidência.

## 13. Critérios de conclusão

O projeto só pode ser declarado concluído quando:

- Todos os requisitos funcionais obrigatórios estiverem implementados.
- A arquitetura estiver documentada e protegida por verificações.
- O domínio estiver isolado de frameworks.
- A persistência e as migrations estiverem funcionando.
- A mensageria e o Outbox estiverem funcionando.
- Os testes obrigatórios estiverem passando.
- A cobertura mínima estiver atendida.
- Docker e execução local estiverem documentados.
- O Agent Engineering Kit estiver criado e utilizado.
- As skills tiverem evidências de evolução.
- As salvaguardas automáticas estiverem implementadas.
- O AI_USAGE.md estiver preenchido com fatos reais.
- README, PRD, SPEC e ADRs estiverem atualizados.
- Não houver dados sensíveis ou segredos no repositório.

Ao final, gere uma matriz de rastreabilidade:

| Requisito | Artefato ou implementação | Evidência | Status |
|---|---|---|---|

Não marque como concluído algo que não tenha evidência verificável.

## 14. Regra de trabalho

Antes de cada fase:

1. Explique o objetivo.
2. Liste os arquivos que pretende criar ou alterar.
3. Indique quais skills serão utilizadas.
4. Indique os critérios de aceite.
5. Execute a fase.
6. Mostre os resultados e verificações.
7. Registre decisões e aprendizados.
8. Aguarde revisão humana quando houver decisão arquitetural, de segurança ou de escopo relevante.

O objetivo não é produzir o máximo de código rapidamente.

O objetivo é entregar um sistema correto, compreensível, extensível e acompanhado de um kit de engenharia que demonstre uso real, evolução e controle de qualidade.
