# ADR-0012 — Salvaguardas automáticas

- Status: Proposta
- Data: 2026-12-08
- Requisitos: KIT-06, RNF-05, RNF-07, RNF-09

## Contexto
Skills orientam; não impedem. É preciso que nem pessoas nem agentes consigam quebrar padrões sem que algo **falhe automaticamente**, local e no CI, com os mesmos comandos.

## Decisão
Adotar o conjunto em camadas descrito em [engineering/safeguards-strategy.md](../engineering/safeguards-strategy.md). Princípios:

1. **Prevenir > detectar > orientar**: classpath/módulos (impede) → ArchUnit/testes (detecta no build) → CI/branch protection (bloqueia merge) → skills (orienta).
2. **Mesmo comando local e CI** (`./mvnw verify` + scripts em `scripts/`); CI não tem lógica própria.
3. **Hook de pre-commit tool-neutral** (git) com checagens rápidas: Spotless, gitleaks, ArchUnit rápido. Vale para humanos e qualquer agente; nenhum hook depende de uma ferramenta de IA.
4. **Branch protection**: PR obrigatório, checks verdes, **revisão humana** (agentes não fazem merge).
5. Cada salvaguarda documenta: padrão protegido, violação detectada, motivo, **o que não garante**, evolução.
6. **Regra de ouro**: um erro real de agente/pessoa vira **teste ou regra automática primeiro**; só depois, se necessário, texto na skill.
7. **Provar que funcionam**: na Fase 5, *violation injection* — commits descartáveis que violam cada regra e evidenciam a falha do CI (registrado em `docs/ai-sessions/`).

## Alternativas consideradas
- Checkstyle + PMD + SpotBugs completos: sobreposição com ArchUnit/Spotless e ruído; avaliar SpotBugs depois, sob demanda.
- OWASP Dependency-Check: lento e dependente de chave NVD; preferidos **Dependabot + dependency-review-action + Trivy** (FS e imagem). Reavaliar.
- Só hooks do Claude Code: não protegem contra humanos nem outras ferramentas.
- **Mutation testing de toda a aplicação como gate inicial**: caro e ruidoso; PIT fica restrito ao `domain` e começa não bloqueante (ADR-0010).

## Consequências
- (+) Quebra de padrão = build vermelho com mensagem clara.
- (−) Manutenção do conjunto; falsos positivos precisam de processo de exceção (comentário + ADR/issue).

## Proteção e skills
É a camada de proteção. Skills: `testing-and-verification`, `architecture-boundaries`, `agent-kit-maintenance`.

## Registro de decisão do autor (2026-12-08, aprovação do plano da Fase 3)
*Acréscimo; o status `Proposta` permanece.* (1) **Sonar é informativo**; **gitleaks e verificação de dependências têm critérios explícitos e bloqueantes no CI** — [safeguards §2.1](../engineering/safeguards-strategy.md). (2) **Pre-commit** pode apenas avisar quando uma ferramenta local faltar; os **gates obrigatórios** rodam no CI. (3) **PIT** permanece informativo até a Fase 5. (4) A **proteção da `main`** é configurada **pelo autor na UI do GitHub**; o agente não a altera por API. (5) A formatação (google-java-format) é aprovada e entra em **commit isolado**, sem mudanças funcionais.
(6) *(Esclarecimento, 2026-12-08 22:25)* O item 7 da decisão (*violation injection* na Fase 5) é a validação **sistemática, reproduzível no CI**; a fatia 3.1 exige antes uma validação **local** (teste + violação controlada + falha + reversão + baseline verde + resultados reais). (7) Os gates de segurança (Trivy, gitleaks, dependency-review) só são considerados validados após execução real dos comandos configurados ([phase-3-plan §0.10–0.11](../engineering/phase-3-plan.md)).
