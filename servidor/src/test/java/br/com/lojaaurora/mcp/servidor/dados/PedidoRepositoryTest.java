package br.com.lojaaurora.mcp.servidor.dados;

import br.com.lojaaurora.mcp.servidor.dominio.ItemPedido;
import br.com.lojaaurora.mcp.servidor.dominio.Pedido;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PedidoRepositoryTest {

    @Test
    void carregaPedidosDoClasspath() {
        PedidoRepository repositorio = PedidoRepository.carregarDoClasspath();

        assertThat(repositorio.quantidadeDePedidos()).isEqualTo(4);
        assertThat(repositorio.listarTodos()).extracting(Pedido::numero)
                .containsExactlyInAnyOrder(
                        "PED-2026-0001",
                        "PED-2026-0002",
                        "PED-2026-0003",
                        "PED-2026-0004");
    }

    @Test
    void buscaPedidoPorNumero() {
        PedidoRepository repositorio = PedidoRepository.carregarDoClasspath();

        Pedido pedido = repositorio.buscarPorNumero("PED-2026-0003").orElseThrow();

        assertThat(pedido.cliente()).isEqualTo("Ana Beatriz Souza");
        assertThat(pedido.status()).isEqualTo("ENTREGUE");
        assertThat(pedido.itens()).hasSize(2);
        assertThat(pedido.total()).isEqualByComparingTo(new BigDecimal("199.70"));
        assertThat(pedido.cepEntrega()).isEqualTo("30140-071");
    }

    @Test
    void devolveVazioQuandoPedidoNaoExiste() {
        PedidoRepository repositorio = PedidoRepository.carregarDoClasspath();

        assertThat(repositorio.buscarPorNumero("PED-2026-9999")).isEmpty();
    }

    @Test
    void rejeitaNumeroDuplicado() {
        ItemPedido item = new ItemPedido("AUR-0001", 1, new BigDecimal("49.90"));
        Pedido pedido = new Pedido(
                "PED-2026-0001",
                "Cliente",
                "2026-01-01",
                "PAGO",
                List.of(item),
                new BigDecimal("49.90"),
                "01310-100");

        assertThatThrownBy(() -> new PedidoRepository(List.of(pedido, pedido)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicado");
    }
}
