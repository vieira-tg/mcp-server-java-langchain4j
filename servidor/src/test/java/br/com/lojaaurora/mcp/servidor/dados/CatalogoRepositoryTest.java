package br.com.lojaaurora.mcp.servidor.dados;

import br.com.lojaaurora.mcp.servidor.dominio.Produto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogoRepositoryTest {

    @Test
    void carregaCatalogoDoClasspath() {
        CatalogoRepository repositorio = CatalogoRepository.carregarDoClasspath();

        assertThat(repositorio.quantidadeDeProdutos()).isEqualTo(6);
        assertThat(repositorio.listarTodos()).extracting(Produto::sku)
                .containsExactlyInAnyOrder(
                        "AUR-0001",
                        "AUR-0002",
                        "AUR-0003",
                        "AUR-0004",
                        "AUR-0005",
                        "AUR-0006");
    }

    @Test
    void buscaProdutoPorSku() {
        CatalogoRepository repositorio = CatalogoRepository.carregarDoClasspath();

        Produto produto = repositorio.buscarPorSku("AUR-0001").orElseThrow();

        assertThat(produto.nome()).isEqualTo("Caneca de cerâmica Aurora");
        assertThat(produto.preco()).isEqualByComparingTo(new BigDecimal("49.90"));
        assertThat(produto.quantidadeEstoque()).isEqualTo(12);
    }

    @Test
    void devolveVazioQuandoSkuNaoExiste() {
        CatalogoRepository repositorio = CatalogoRepository.carregarDoClasspath();

        assertThat(repositorio.buscarPorSku("AUR-9999")).isEmpty();
    }

    @Test
    void rejeitaSkuDuplicado() {
        Produto produto = new Produto(
                "AUR-0001",
                "Produto",
                "Descrição",
                new BigDecimal("10.00"),
                1,
                "Casa");

        assertThatThrownBy(() -> new CatalogoRepository(java.util.List.of(produto, produto)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU duplicado");
    }
}
