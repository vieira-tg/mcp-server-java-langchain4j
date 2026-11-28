package br.com.lojaaurora.mcp.servidor.dominio;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Produto do catálogo fictício da Loja Aurora.
 *
 * <p>Este record é carregado de {@code catalogo.json} e nunca é alterado em tempo de execução.
 *
 * @param sku código único no formato {@code AUR-0000}
 * @param nome nome comercial do produto
 * @param descricao descrição curta para exibição
 * @param preco preço unitário em reais
 * @param quantidadeEstoque quantidade disponível no estoque
 * @param categoria categoria comercial do produto
 */
public record Produto(
        String sku,
        String nome,
        String descricao,
        BigDecimal preco,
        int quantidadeEstoque,
        String categoria) {

    /**
     * Valida os dados básicos do produto na desserialização.
     */
    public Produto {
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(nome, "nome");
        Objects.requireNonNull(descricao, "descricao");
        Objects.requireNonNull(preco, "preco");
        Objects.requireNonNull(categoria, "categoria");

        // Dados inválidos no JSON devem falhar na subida, não no meio de uma conversa.
        if (sku.isBlank() || nome.isBlank()) {
            throw new IllegalArgumentException("SKU e nome do produto são obrigatórios");
        }
        if (preco.signum() < 0) {
            throw new IllegalArgumentException("Preço não pode ser negativo para o SKU " + sku);
        }
        if (quantidadeEstoque < 0) {
            throw new IllegalArgumentException("Estoque não pode ser negativo para o SKU " + sku);
        }
    }
}
