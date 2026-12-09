package br.com.itau.people.application.shared;

import java.util.UUID;

/** Porta de geração de identificadores (mantém o domínio determinístico e testável). */
public interface IdGenerator {

  UUID next();
}
