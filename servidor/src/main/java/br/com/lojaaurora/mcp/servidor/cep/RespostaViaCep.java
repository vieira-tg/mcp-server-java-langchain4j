package br.com.lojaaurora.mcp.servidor.cep;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Formato de resposta da API ViaCEP.
 *
 * <p>A API devolve {@code erro: true} para CEP inexistente, com HTTP 200. Os demais campos podem
 * vir ausentes em endereços sem logradouro ou complemento.
 *
 * @param cep CEP retornado com hífen
 * @param logradouro logradouro encontrado
 * @param complemento complemento encontrado
 * @param bairro bairro encontrado
 * @param localidade cidade encontrada
 * @param uf unidade federativa
 * @param erro indicador de CEP inexistente
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RespostaViaCep(
        String cep,
        String logradouro,
        String complemento,
        String bairro,
        String localidade,
        String uf,
        Boolean erro) {
}
