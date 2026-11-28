package br.com.lojaaurora.mcp.servidor.dados;

import br.com.lojaaurora.mcp.servidor.dominio.Pedido;
import com.fasterxml.jackson.core.type.TypeReference;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Repositório somente leitura dos pedidos fictícios da Loja Aurora.
 *
 * <p>Os dados são carregados de {@code /pedidos.json} e indexados por número na construção.
 */
public final class PedidoRepository {

    private static final String CAMINHO_PADRAO = "/pedidos.json";

    private final Map<String, Pedido> pedidosPorNumero;

    /**
     * Cria o repositório a partir de uma lista já desserializada.
     *
     * <p>O construtor é público para permitir testes com dados controlados.
     *
     * @param pedidos pedidos da loja
     */
    public PedidoRepository(List<Pedido> pedidos) {
        Map<String, Pedido> indice = new HashMap<>();

        // Laço explícito: valida duplicidade e monta o índice em uma única passada.
        for (Pedido pedido : pedidos) {
            Pedido anterior = indice.putIfAbsent(pedido.numero(), pedido);
            if (anterior != null) {
                // Número repetido indica dado inconsistente e deve falhar cedo.
                throw new IllegalArgumentException("Número de pedido duplicado: " + pedido.numero());
            }
        }

        this.pedidosPorNumero = Collections.unmodifiableMap(indice);
    }

    /**
     * Carrega os pedidos do classpath.
     *
     * @return repositório pronto para consulta
     */
    public static PedidoRepository carregarDoClasspath() {
        try {
            List<Pedido> pedidos = JsonClasspath.ler(CAMINHO_PADRAO, new TypeReference<>() {
            });
            return new PedidoRepository(pedidos);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao carregar " + CAMINHO_PADRAO, e);
        }
    }

    /**
     * Busca um pedido pelo número exato.
     *
     * @param numero número já normalizado
     * @return pedido encontrado ou {@link Optional#empty()}
     */
    public Optional<Pedido> buscarPorNumero(String numero) {
        return Optional.ofNullable(pedidosPorNumero.get(numero));
    }

    /**
     * Retorna uma cópia imutável de todos os pedidos.
     *
     * @return pedidos da loja
     */
    public List<Pedido> listarTodos() {
        return List.copyOf(pedidosPorNumero.values());
    }

    /**
     * Informa quantos pedidos existem no repositório.
     *
     * @return quantidade de pedidos
     */
    public int quantidadeDePedidos() {
        return pedidosPorNumero.size();
    }
}
