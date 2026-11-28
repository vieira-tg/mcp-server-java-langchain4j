package br.com.lojaaurora.mcp.servidor.dados;

import br.com.lojaaurora.mcp.servidor.dominio.Produto;
import com.fasterxml.jackson.core.type.TypeReference;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Repositório somente leitura do catálogo fictício da Loja Aurora.
 *
 * <p>Os dados são carregados de {@code /catalogo.json} e indexados por SKU na construção.
 */
public final class CatalogoRepository {

    private static final String CAMINHO_PADRAO = "/catalogo.json";

    private final Map<String, Produto> produtosPorSku;

    /**
     * Cria o repositório a partir de uma lista já desserializada.
     *
     * <p>O construtor é público para permitir testes com dados controlados.
     *
     * @param produtos produtos do catálogo
     */
    public CatalogoRepository(List<Produto> produtos) {
        Map<String, Produto> indice = new HashMap<>();

        // Laço explícito: o índice precisa ser construído e validado item a item.
        for (Produto produto : produtos) {
            Produto anterior = indice.putIfAbsent(produto.sku(), produto);
            if (anterior != null) {
                // SKU duplicado tornaria a consulta ambígua; falhar na subida é melhor.
                throw new IllegalArgumentException("SKU duplicado no catálogo: " + produto.sku());
            }
        }

        this.produtosPorSku = Collections.unmodifiableMap(indice);
    }

    /**
     * Carrega o catálogo do classpath.
     *
     * @return repositório pronto para consulta
     */
    public static CatalogoRepository carregarDoClasspath() {
        try {
            List<Produto> produtos = JsonClasspath.ler(CAMINHO_PADRAO, new TypeReference<>() {
            });
            return new CatalogoRepository(produtos);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao carregar " + CAMINHO_PADRAO, e);
        }
    }

    /**
     * Busca um produto pelo SKU exato.
     *
     * @param sku SKU já normalizado
     * @return produto encontrado ou {@link Optional#empty()}
     */
    public Optional<Produto> buscarPorSku(String sku) {
        return Optional.ofNullable(produtosPorSku.get(sku));
    }

    /**
     * Retorna uma cópia imutável de todos os produtos.
     *
     * @return produtos do catálogo
     */
    public List<Produto> listarTodos() {
        return List.copyOf(produtosPorSku.values());
    }

    /**
     * Informa quantos produtos existem no catálogo.
     *
     * @return quantidade de produtos
     */
    public int quantidadeDeProdutos() {
        return produtosPorSku.size();
    }
}
