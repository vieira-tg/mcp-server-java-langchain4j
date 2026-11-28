package br.com.lojaaurora.mcp.servidor.dominio;

import java.util.Objects;

/**
 * Endereço retornado pela consulta de CEP.
 *
 * <p>Campos sem informação na base dos Correios podem vir vazios; o record preserva o que a API
 * devolveu, sem inventar complemento ou logradouro.
 *
 * @param cep CEP consultado, apenas dígitos
 * @param logradouro nome da rua ou avenida
 * @param complemento complemento retornado pela ViaCEP, quando existir
 * @param bairro bairro do endereço
 * @param cidade cidade do endereço
 * @param uf unidade federativa com duas letras
 */
public record EnderecoCep(
        String cep,
        String logradouro,
        String complemento,
        String bairro,
        String cidade,
        String uf) {

    /**
     * Normaliza campos nulos para string vazia e valida o CEP.
     */
    public EnderecoCep {
        Objects.requireNonNull(cep, "cep");

        // A API pode omitir campos; normalizar evita "null" no JSON entregue ao modelo.
        logradouro = logradouro == null ? "" : logradouro;
        complemento = complemento == null ? "" : complemento;
        bairro = bairro == null ? "" : bairro;
        cidade = cidade == null ? "" : cidade;
        uf = uf == null ? "" : uf;

        if (!cep.matches("\\d{8}")) {
            throw new IllegalArgumentException("CEP deve conter exatamente 8 dígitos");
        }
    }
}
