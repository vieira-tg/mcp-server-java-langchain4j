package br.com.lojaaurora.mcp.cliente;

import com.github.tomakehurst.wiremock.WireMockServer;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.stdio.StdioMcpTransport;
import dev.langchain4j.service.tool.ToolExecutionResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teste de integração real: o cliente LangChain4j inicia o JAR do servidor por stdio, lista as tools
 * e executa cada uma. A ViaCEP é simulada com WireMock para o teste ser determinístico.
 */
class ServidorStdioIT {

    private static WireMockServer wireMock;

    @BeforeAll
    static void iniciarWireMock() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();
        wireMock.stubFor(get(urlEqualTo("/ws/01310100/json/"))
                .willReturn(okJson("""
                        {
                          "cep": "01310-100",
                          "logradouro": "Avenida Paulista",
                          "complemento": "de 1 ao fim - lado ímpar",
                          "bairro": "Bela Vista",
                          "localidade": "São Paulo",
                          "uf": "SP"
                        }
                        """)));
    }

    @AfterAll
    static void pararWireMock() {
        wireMock.stop();
    }

    @Test
    void listaEExecutaTodasAsToolsPeloTransporteStdio() throws Exception {
        Path servidorJar = Path.of(
                        System.getProperty("mcp.server.jar", "../servidor/target/servidor-all.jar"))
                .toAbsolutePath()
                .normalize();

        assertThat(servidorJar)
                .as("JAR do servidor deve existir antes do teste de integração")
                .isRegularFile();

        StdioMcpTransport transporte = new StdioMcpTransport.Builder()
                .command(List.of(javaExecutavel(), "-jar", servidorJar.toString()))
                .environment(Map.of(
                        "VIACEP_BASE_URL", wireMock.baseUrl(),
                        "VIACEP_TIMEOUT_SECONDS", "5"))
                .logEvents(false)
                .build();

        try (McpClient cliente = new DefaultMcpClient.Builder()
                .transport(transporte)
                .clientName("teste-integracao-loja-aurora")
                .clientVersion("1.0.0")
                .protocolVersion("2025-11-25")
                .autoHealthCheck(false)
                .build()) {

            List<ToolSpecification> tools = cliente.listTools();

            assertThat(tools).extracting(ToolSpecification::name)
                    .containsExactlyInAnyOrder(
                            "consultar_estoque",
                            "buscar_pedido",
                            "consultar_cep");

            ToolExecutionResult estoque = chamar(
                    cliente, "consultar_estoque", "{\"sku\":\"AUR-0001\"}");
            assertThat(estoque.isError()).isFalse();
            assertThat(estoque.resultText())
                    .contains("AUR-0001")
                    .contains("Caneca")
                    .contains("49.9");

            ToolExecutionResult pedido = chamar(
                    cliente, "buscar_pedido", "{\"numero\":\"PED-2026-0004\"}");
            assertThat(pedido.isError()).isFalse();
            assertThat(pedido.resultText())
                    .contains("PED-2026-0004")
                    .contains("PAGO")
                    .contains("108.4");

            ToolExecutionResult cep = chamar(
                    cliente, "consultar_cep", "{\"cep\":\"01310-100\"}");
            assertThat(cep.isError()).isFalse();
            assertThat(cep.resultText())
                    .contains("01310100")
                    .contains("Avenida Paulista")
                    .contains("Bela Vista")
                    .contains("São Paulo")
                    .contains("SP");
        }
    }

    /**
     * Executa uma tool e devolve o resultado cru do servidor.
     */
    private static ToolExecutionResult chamar(McpClient cliente, String nome, String argumentosJson) {
        ToolExecutionRequest requisicao = ToolExecutionRequest.builder()
                .id(UUID.randomUUID().toString())
                .name(nome)
                .arguments(argumentosJson)
                .build();

        return cliente.executeTool(requisicao);
    }

    /**
     * Resolve o executável Java da JVM que está rodando os testes.
     */
    private static String javaExecutavel() {
        String sistema = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String nome = sistema.contains("win") ? "java.exe" : "java";
        return Path.of(System.getProperty("java.home"), "bin", nome).toString();
    }
}
