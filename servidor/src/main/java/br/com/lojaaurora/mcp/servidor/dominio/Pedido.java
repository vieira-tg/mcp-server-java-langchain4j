package br.com.lojaaurora.mcp.servidor.dominio;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Pedido fictício da Loja Aurora.
 *
 * @param numero número no formato {@code PED-AAAA-NNNN}
 * @param cliente nome fictício da pessoa compradora
 * @param data data do pedido no formato ISO {@code AAAA-MM-DD}
 * @param status situação atual do pedido
 * @param itens itens comprados, em ordem de exibição
 * @param total valor total do pedido em reais
 * @param cepEntrega CEP de entrega com ou sem hífen
 */
public record Pedido(
        String numero,
        String cliente,
        String data,
        String status,
        List<ItemPedido> itens,
        BigDecimal total,
        String cepEntrega) {

    /**
     * Copia a lista para impedir alterações externas depois da criação do record.
     */
    public Pedido {
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(cliente, "cliente");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(itens, "itens");
        Objects.requireNonNull(total, "total");
        Objects.requireNonNull(cepEntrega, "cepEntrega");

        if (numero.isBlank() || cliente.isBlank()) {
            throw new IllegalArgumentException("Número e cliente do pedido são obrigatórios");
        }
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Pedido sem itens: " + numero);
        }
        if (total.signum() < 0) {
            throw new IllegalArgumentException("Total não pode ser negativo no pedido " + numero);
        }
        // Cópia defensiva: o record é imutável, mas a lista recebida poderia ser mutável.
        itens = List.copyOf(itens);
    }
}
