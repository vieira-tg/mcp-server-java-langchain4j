package br.com.lojaaurora.mcp.servidor.cep;

/**
 * Falha controlada na consulta ao serviço ViaCEP.
 *
 * <p>A mensagem é segura para ser devolvida ao modelo: não inclui corpo bruto, stack trace ou
 * detalhes internos da rede.
 */
public class ViaCepException extends RuntimeException {

    /**
     * Cria a exceção com uma mensagem segura.
     *
     * @param mensagem descrição curta do problema
     */
    public ViaCepException(String mensagem) {
        super(mensagem);
    }

    /**
     * Cria a exceção com uma mensagem segura e a causa original para diagnóstico local.
     *
     * @param mensagem descrição curta do problema
     * @param causa causa original
     */
    public ViaCepException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
