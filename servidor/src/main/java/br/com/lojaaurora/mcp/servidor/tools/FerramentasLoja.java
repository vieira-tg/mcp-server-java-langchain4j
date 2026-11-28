package br.com.lojaaurora.mcp.servidor.tools;

import br.com.lojaaurora.mcp.servidor.cep.ViaCepClient;
import br.com.lojaaurora.mcp.servidor.dados.CatalogoRepository;
import br.com.lojaaurora.mcp.servidor.dados.PedidoRepository;
import br.com.lojaaurora.mcp.servidor.dominio.EnderecoCep;
import br.com.lojaaurora.mcp.servidor.dominio.EstoqueProduto;
import br.com.lojaaurora.mcp.servidor.dominio.ItemPedido;
import br.com.lojaaurora.mcp.servidor.dominio.Pedido;
import br.com.lojaaurora.mcp.servidor.dominio.Produto;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

/**
 * Tools MCP somente leitura da Loja Aurora.
 *
 * <p>Cada método público anotado com {@link Tool} é convertido em uma tool MCP pelo módulo
 * comunitário. Os argumentos vêm do cliente e são tratados como dados não confiáveis: formato,
 * tamanho e existência são validados antes de qualquer consulta.
 */
public final class FerramentasLoja {

    private static final String SKU_PADRAO = "^AUR-\\d{4}$";
    private static final String PEDIDO_PADRAO = "^PED-\\d{4}-\\d{4}$";
    private static final String CEP_PADRAO = "^\\d{8}$";

    private final CatalogoRepository catalogo;
    private final PedidoRepository pedidos;
    private final ViaCepClient viaCep;

    /**
     * Cria as ferramentas com os repositórios e o cliente de CEP informados.
     *
     * <p>O construtor é público para testes de integração e testes diretos das tools.
     *
     * @param catalogo repositório do catálogo
     * @param pedidos repositório de pedidos
     * @param viaCep cliente da ViaCEP
     */
    public FerramentasLoja(CatalogoRepository catalogo, PedidoRepository pedidos, ViaCepClient viaCep) {
        this.catalogo = Objects.requireNonNull(catalogo, "catalogo");
        this.pedidos = Objects.requireNonNull(pedidos, "pedidos");
        this.viaCep = Objects.requireNonNull(viaCep, "viaCep");
    }

    /**
     * Monta as ferramentas a partir dos JSON do classpath e das variáveis de ambiente.
     *
     * <p>Variáveis lidas: {@code VIACEP_BASE_URL} e {@code VIACEP_TIMEOUT_SECONDS}.
     *
     * @return instância pronta para registrar no servidor MCP
     */
    public static FerramentasLoja criar() {
        String base = System.getenv().getOrDefault("VIACEP_BASE_URL", "https://viacep.com.br").trim();
        int timeoutSegundos = lerInteiroPositivo("VIACEP_TIMEOUT_SECONDS", 5, 30);

        ViaCepClient clienteCep = new ViaCepClient(URI.create(base), Duration.ofSeconds(timeoutSegundos));
        return new FerramentasLoja(
                CatalogoRepository.carregarDoClasspath(),
                PedidoRepository.carregarDoClasspath(),
                clienteCep);
    }

    /**
     * Consulta preço e disponibilidade de um produto pelo SKU.
     *
     * @param sku código no formato {@code AUR-0000}, com ou sem espaços nas pontas
     * @return estoque e preço do produto
     * @throws IllegalArgumentException se o SKU for inválido ou não existir
     */
    @Tool(
            name = "consultar_estoque",
            value = "Consulta a quantidade disponível e o preço de um produto do catálogo da Loja Aurora "
                    + "pelo SKU. Use quando a pessoa perguntar se um item tem estoque, quanto custa ou se "
                    + "está disponível. Não altera dados.")
    public EstoqueProduto consultarEstoque(
            @P(name = "sku", description = "SKU do produto no formato AUR-0000, por exemplo AUR-0001")
            String sku) {
        String skuNormalizado = normalizarSku(sku);

        Produto produto = catalogo.buscarPorSku(skuNormalizado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "SKU não encontrado no catálogo: " + skuNormalizado));

        // A resposta é montada apenas com os campos necessários; descrição e categoria ficam de fora.
        return new EstoqueProduto(
                produto.sku(),
                produto.nome(),
                produto.preco(),
                produto.quantidadeEstoque(),
                produto.quantidadeEstoque() > 0);
    }

    /**
     * Busca um pedido pelo número.
     *
     * @param numero número no formato {@code PED-AAAA-NNNN}
     * @return pedido encontrado, com itens e total
     * @throws IllegalArgumentException se o número for inválido ou não existir
     * @throws IllegalStateException se o total gravado não conferir com os itens
     */
    @Tool(
            name = "buscar_pedido",
            value = "Busca um pedido da Loja Aurora pelo número no formato PED-AAAA-NNNN. Retorna status, "
                    + "itens, total e CEP de entrega. Use para acompanhar pedidos. Não altera dados.")
    public Pedido buscarPedido(
            @P(name = "numero", description = "Número do pedido no formato PED-AAAA-NNNN, por exemplo PED-2026-0001")
            String numero) {
        String numeroNormalizado = normalizarNumeroPedido(numero);

        Pedido pedido = pedidos.buscarPorNumero(numeroNormalizado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Pedido não encontrado: " + numeroNormalizado));

        BigDecimal totalCalculado = BigDecimal.ZERO;

        // Laço explícito: confere o total do JSON contra os itens antes de expor o pedido ao modelo.
        for (ItemPedido item : pedido.itens()) {
            totalCalculado = totalCalculado.add(item.subtotal());
        }

        if (totalCalculado.compareTo(pedido.total()) != 0) {
            // Dado inconsistente é erro de servidor, não do cliente; não devolve detalhes internos.
            throw new IllegalStateException("Os dados do pedido estão inconsistentes.");
        }

        return pedido;
    }

    /**
     * Consulta o endereço de um CEP brasileiro na ViaCEP.
     *
     * @param cep CEP com oito dígitos, com ou sem hífen
     * @return endereço retornado pela ViaCEP
     * @throws IllegalArgumentException se o CEP tiver formato inválido
     * @throws br.com.lojaaurora.mcp.servidor.cep.CepNaoEncontradoException se o CEP não existir
     * @throws br.com.lojaaurora.mcp.servidor.cep.ViaCepException se a consulta falhar
     */
    @Tool(
            name = "consultar_cep",
            value = "Consulta o endereço de um CEP brasileiro de 8 dígitos usando a API pública ViaCEP. "
                    + "Retorna logradouro, bairro, cidade e UF. Use quando a pessoa informar um CEP; não "
                    + "use para CEPs fora do Brasil. Não altera dados.")
    public EnderecoCep consultarCep(
            @P(name = "cep", description = "CEP brasileiro com 8 dígitos, com ou sem hífen, por exemplo 01310-100")
            String cep) {
        String cepNormalizado = normalizarCep(cep);
        return viaCep.consultar(cepNormalizado);
    }

    /**
     * Normaliza e valida o SKU recebido do cliente.
     */
    private static String normalizarSku(String sku) {
        String valor = exigirTexto(sku, "sku").toUpperCase(Locale.ROOT);

        // Limite de tamanho antes do regex para descartar entradas claramente abusivas.
        if (valor.length() > 20 || !valor.matches(SKU_PADRAO)) {
            throw new IllegalArgumentException("SKU inválido. Use o formato AUR-0000.");
        }
        return valor;
    }

    /**
     * Normaliza e valida o número do pedido recebido do cliente.
     */
    private static String normalizarNumeroPedido(String numero) {
        String valor = exigirTexto(numero, "numero").toUpperCase(Locale.ROOT);

        // Limite de tamanho antes do regex para descartar entradas claramente abusivas.
        if (valor.length() > 32 || !valor.matches(PEDIDO_PADRAO)) {
            throw new IllegalArgumentException("Número de pedido inválido. Use o formato PED-AAAA-NNNN.");
        }
        return valor;
    }

    /**
     * Normaliza e valida o CEP recebido do cliente.
     */
    private static String normalizarCep(String cep) {
        String valor = exigirTexto(cep, "cep");

        // Aceita o formato visual 00000-000 e envia apenas dígitos para a API.
        valor = valor.replace("-", "");

        if (!valor.matches(CEP_PADRAO)) {
            throw new IllegalArgumentException("CEP inválido. Informe 8 dígitos, com ou sem hífen.");
        }
        return valor;
    }

    /**
     * Garante que o argumento seja texto não vazio e dentro de um limite seguro.
     */
    private static String exigirTexto(String valor, String campo) {
        if (valor == null) {
            throw new IllegalArgumentException("O campo '" + campo + "' é obrigatório.");
        }

        String texto = valor.trim();
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("O campo '" + campo + "' não pode ser vazio.");
        }
        if (texto.length() > 64) {
            throw new IllegalArgumentException("O campo '" + campo + "' excede o tamanho máximo permitido.");
        }
        return texto;
    }

    /**
     * Lê um inteiro positivo de variável de ambiente, com padrão e limite superior.
     */
    private static int lerInteiroPositivo(String nome, int padrao, int maximo) {
        String bruto = System.getenv(nome);
        if (bruto == null || bruto.isBlank()) {
            return padrao;
        }

        try {
            int valor = Integer.parseInt(bruto.trim());
            if (valor <= 0 || valor > maximo) {
                throw new IllegalArgumentException(
                        "A variável " + nome + " deve estar entre 1 e " + maximo + ".");
            }
            return valor;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("A variável " + nome + " deve ser um número inteiro.", e);
        }
    }
}
