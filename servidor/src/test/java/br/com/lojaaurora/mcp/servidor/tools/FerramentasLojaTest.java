package br.com.lojaaurora.mcp.servidor.tools;

import br.com.lojaaurora.mcp.servidor.cep.ViaCepClient;
import br.com.lojaaurora.mcp.servidor.dados.CatalogoRepository;
import br.com.lojaaurora.mcp.servidor.dados.PedidoRepository;
import br.com.lojaaurora.mcp.servidor.dominio.EstoqueProduto;
import br.com.lojaaurora.mcp.servidor.dominio.Pedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FerramentasLojaTest {

    private FerramentasLoja ferramentas;

    @BeforeEach
    void preparar() {
        // Cliente de CEP aponta para uma porta local sem servidor; estes testes não chamam CEP.
        ViaCepClient cep = new ViaCepClient(URI.create("http://127.0.0.1:9"), Duration.ofSeconds(1));
        ferramentas = new FerramentasLoja(
                CatalogoRepository.carregarDoClasspath(),
                PedidoRepository.carregarDoClasspath(),
                cep);
    }

    @Test
    void consultaEstoqueDisponivel() {
        EstoqueProduto estoque = ferramentas.consultarEstoque("AUR-0001");

        assertThat(estoque.sku()).isEqualTo("AUR-0001");
        assertThat(estoque.nome()).isEqualTo("Caneca de cerâmica Aurora");
        assertThat(estoque.preco()).isEqualByComparingTo(new BigDecimal("49.90"));
        assertThat(estoque.quantidadeDisponivel()).isEqualTo(12);
        assertThat(estoque.disponivel()).isTrue();
    }

    @Test
    void consultaEstoqueEsgotado() {
        EstoqueProduto estoque = ferramentas.consultarEstoque("aur-0003");

        assertThat(estoque.quantidadeDisponivel()).isZero();
        assertThat(estoque.disponivel()).isFalse();
    }

    @Test
    void normalizaEspacosDoSku() {
        EstoqueProduto estoque = ferramentas.consultarEstoque("  AUR-0004  ");

        assertThat(estoque.sku()).isEqualTo("AUR-0004");
    }

    @Test
    void rejeitaSkuInvalido() {
        assertThatThrownBy(() -> ferramentas.consultarEstoque("AUR-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU inválido");
    }

    @Test
    void rejeitaSkuInexistente() {
        assertThatThrownBy(() -> ferramentas.consultarEstoque("AUR-9999"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("não encontrado");
    }

    @Test
    void rejeitaSkuNulo() {
        assertThatThrownBy(() -> ferramentas.consultarEstoque(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("obrigatório");
    }

    @Test
    void buscaPedidoComItensETotal() {
        Pedido pedido = ferramentas.buscarPedido("PED-2026-0004");

        assertThat(pedido.numero()).isEqualTo("PED-2026-0004");
        assertThat(pedido.status()).isEqualTo("PAGO");
        assertThat(pedido.itens()).hasSize(2);
        assertThat(pedido.total()).isEqualByComparingTo(new BigDecimal("108.40"));
    }

    @Test
    void normalizaMinusculasDoNumeroDoPedido() {
        Pedido pedido = ferramentas.buscarPedido(" ped-2026-0002 ");

        assertThat(pedido.numero()).isEqualTo("PED-2026-0002");
    }

    @Test
    void rejeitaNumeroDePedidoInvalido() {
        assertThatThrownBy(() -> ferramentas.buscarPedido("PED-26-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Número de pedido inválido");
    }

    @Test
    void rejeitaPedidoInexistente() {
        assertThatThrownBy(() -> ferramentas.buscarPedido("PED-2026-9999"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("não encontrado");
    }

    @Test
    void rejeitaCepComFormatoInvalidoSemChamarApi() {
        assertThatThrownBy(() -> ferramentas.consultarCep("0131-100"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CEP inválido");
    }

    @Test
    void rejeitaCepComLetras() {
        assertThatThrownBy(() -> ferramentas.consultarCep("0131010A"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CEP inválido");
    }
}
