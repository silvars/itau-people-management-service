package br.com.itau.people.application.shared;

/**
 * Uma violação de integridade do banco escapou de um caso de uso sem ser traduzida para um erro de
 * negócio — nenhuma constraint reconhecida pelo repositório (Fase 5.2, gap B4). A mensagem original
 * do driver/Hibernate pode ecoar o valor de uma coluna (RN-11) e por isso nunca atravessa esta
 * classe: só o nome da exceção original (seguro, sem dado pessoal) entra na mensagem.
 *
 * <p>Deliberadamente **não** estende {@link ApplicationException}: isso não é um conflito de
 * negócio com código estável (decisão da Fase 5.2 — não mascarar erro técnico desconhecido como
 * conflito sem justificativa). A interface trata como erro inesperado genérico (HTTP 500), como
 * qualquer exceção sem mapeamento específico.
 *
 * <p>Fica em {@code application.shared} (Java puro, sem Spring) para que {@code infrastructure}
 * (que reconhece o tipo original do Spring) e {@code interfaces} (que só conhece {@code
 * application}) compartilhem o mesmo tipo sem {@code interfaces} depender de persistência.
 */
public final class UnmappedPersistenceFailureException extends RuntimeException {

  public UnmappedPersistenceFailureException(Class<? extends Throwable> originalType) {
    super(
        "violação de integridade do banco sem constraint reconhecida (causa original: "
            + originalType.getSimpleName()
            + "); detalhe suprimido (RN-11)");
  }
}
