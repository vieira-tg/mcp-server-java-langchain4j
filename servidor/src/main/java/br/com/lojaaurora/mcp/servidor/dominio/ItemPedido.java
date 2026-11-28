package br.com.lojaaurora.mcp.servidor.dominio;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Item de um pedido fictício da Loja Aurora.
 *
 * @param sku código do produto comprado
 * @param quantidade unidades compradas
 * @param precoUnitario preço unitário praticado no momento da compra
 */
public record ItemPedido(String sku, int quantidade, BigDecimal precoUnitario) {

    /**
     * Valida os campos do item na leitura do JSON.
     */
    public ItemPedido {
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(precoUnitario, "precoUnitario");

        if (sku.isBlank()) {
            throw new IllegalArgumentException("SKU do item é obrigatório");
        }
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Quantidade do item deve ser positiva");
        }
        if (precoUnitario.signum() < 0) {
            throw new IllegalArgumentException("Preço unitário não pode ser negativo");
        }
    }

    /**
     * Calcula o subtotal do item sem arredondamentos intermediários.
     *
     * @return preço unitário multiplicado pela quantidade
     */
    public BigDecimal subtotal() {
        return precoUnitario.multiply(BigDecimal.valueOf(quantidade));
    }
}
