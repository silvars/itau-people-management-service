# ADR-0001 — Registrar decisões de arquitetura

- Status: Proposta
- Data: 2026-12-08
- Requisitos: KIT-02, RNF-02

## Contexto
O desafio avalia clareza arquitetural e a capacidade de outra pessoa/agente evoluir o sistema. Sem registro, decisões viram folclore e agentes as reinventam a cada sessão.

## Decisão
Registrar toda decisão arquiteturalmente significativa em `docs/adr/NNNN-titulo.md` (template em [README](README.md)). ADRs são imutáveis após aceitas; reversões geram nova ADR. Skills e documentação **referenciam ADRs pelo número**, nunca copiam seu conteúdo.

## Alternativas consideradas
- Wiki externa: sai do repositório, não versiona junto do código, agente não lê.
- Apenas `spec.md`: mistura *o que* e *por quê*, sem histórico de alternativas.

## Consequências
- (+) Histórico auditável; o agente consegue citar o motivo de uma regra.
- (−) Disciplina: PR que muda arquitetura sem ADR deve ser recusado (checklist do PR template).

## Proteção e skills
Checklist do PR template; `kit-lint` valida que links `ADR-NNNN` citados em skills existem. Skill: `architecture-boundaries` (aponta para as ADRs).
