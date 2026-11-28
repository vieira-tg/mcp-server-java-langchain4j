package br.com.lojaaurora.mcp.servidor.dominio;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Resposta da tool {@code consultar_estoque}.
 *
 * <p>Expõe apenas o necessário para o modelo responder sobre disponibilidade e preço, sem detalhes
 * internos do catálogo.
 *
 * @param sku código do produto consultado
 * @param nome nome comercial do produto
 * @param preco preço unitário em reais
 * @param quantidadeDisponivel quantidade atualmente disponível
 * @param disponivel {@code true} quando há pelo menos uma unidade
 */
public record EstoqueProduto(
        String sku,
        String nome,
        BigDecimal preco,
        int quantidadeDisponivel,
        boolean disponivel) {

    /**
     * Garante consistência entre quantidade e indicador de disponibilidade.
     */
    public EstoqueProduto {
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(nome, "nome");
        Objects.requireNonNull(preco, "preco");

        if (quantidadeDisponivel < 0) {
            throw new IllegalArgumentException("Quantidade disponível não pode ser negativa");
        }
        // O indicador é derivado para que o modelo nunca receba um par contraditório.
        disponivel = quantidadeDisponivel > 0;
    }
}
