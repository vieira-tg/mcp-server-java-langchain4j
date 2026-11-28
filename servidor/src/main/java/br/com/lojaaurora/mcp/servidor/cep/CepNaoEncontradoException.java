package br.com.lojaaurora.mcp.servidor.cep;

/**
 * Indica que a ViaCEP respondeu sem erro de transporte, mas não encontrou o CEP informado.
 */
public final class CepNaoEncontradoException extends ViaCepException {

    /**
     * Cria a exceção para um CEP inexistente.
     *
     * @param cep CEP consultado, apenas dígitos
     */
    public CepNaoEncontradoException(String cep) {
        super("CEP não encontrado: " + cep);
    }
}
