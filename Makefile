# Atalhos para os comandos documentados no README. Requer JDK 21 (veja docs/engineering/development-environment.md).
.PHONY: help test-fast test format format-check check-migrations hooks local up down smoke clean

help:
	@echo "make test-fast  testes unitários (sem Docker)"
	@echo "make test       build completo: unitários + integração + Spotless + gates de cobertura (exige Docker)"
	@echo "make format     aplica a formatação (Spotless / google-java-format)"
	@echo "make format-check  verifica a formatação sem alterar arquivos"
	@echo "make check-migrations  reprova se uma migration já publicada em origin/main foi alterada"
	@echo "make hooks      ativa o pre-commit local (.githooks)"
	@echo "make local      sobe a API sem Docker (Java 21 + H2) em http://localhost:8080"
	@echo "make up         sobe API + PostgreSQL + Kafka com Docker Compose e espera ficarem saudáveis"
	@echo "make down       derruba o Compose e remove volumes"
	@echo "make smoke      fluxos básicos contra http://localhost:8080 (APP_PORT para mudar)"
	@echo "make clean      remove artefatos de build (target/)"

test-fast:
	./mvnw -pl domain,application test

test:
	./mvnw verify

format:
	./mvnw -q spotless:apply

format-check:
	./mvnw -q spotless:check

check-migrations:
	scripts/check-migrations-immutable.sh

hooks:
	scripts/install-hooks.sh

local:
	./mvnw -q -DskipTests package
	java -jar app/target/people-app-0.1.0-SNAPSHOT.jar --spring.profiles.active=local

up:
	docker compose up -d --build --wait

down:
	docker compose down -v

smoke:
	scripts/smoke.sh http://localhost:$${APP_PORT:-8080}

clean:
	./mvnw -q clean
