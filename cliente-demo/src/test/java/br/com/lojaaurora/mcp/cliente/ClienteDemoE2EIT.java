package br.com.lojaaurora.mcp.cliente;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teste de contrato ponta a ponta do cliente demo.
 *
 * <p>O Ollama é simulado com WireMock: a primeira chamada devolve um {@code tool_call} para
 * {@code consultar_estoque}; a segunda devolve a resposta final. Isso valida o caminho completo
 * {@code ClienteDemoMain -> OllamaChatModel -> AiServices -> McpToolProvider -> servidor stdio}
 * sem depender de um modelo baixado. A validação com um modelo real é feita manualmente.
 */
class ClienteDemoE2EIT {

    private static WireMockServer wireMock;

    @BeforeAll
    static void iniciarWireMock() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();
    }

    @AfterAll
    static void pararWireMock() {
        wireMock.stop();
    }

    @BeforeEach
    void prepararStubs() {
        wireMock.resetAll();
        wireMock.resetScenarios();

        // Primeira resposta do "modelo": pede a tool de estoque.
        wireMock.stubFor(post(urlPathEqualTo("/api/chat"))
                .inScenario("ollama")
                .whenScenarioStateIs(STARTED)
                .willReturn(okJson("""
                        {
                          "model": "mock-tool-calling",
                          "created_at": "2026-11-28T00:00:00Z",
                          "message": {
                            "role": "assistant",
                            "content": "",
                            "tool_calls": [
                              {
                                "id": "call_1",
                                "function": {
                                  "name": "consultar_estoque",
                                  "arguments": { "sku": "AUR-0001" }
                                }
                              }
                            ]
                          },
                          "done_reason": "stop",
                          "done": true,
                          "prompt_eval_count": 10,
                          "eval_count": 5
                        }
                        """))
                .willSetStateTo("resposta-final"));

        // Segunda resposta: o modelo já recebeu o resultado da tool.
        wireMock.stubFor(post(urlPathEqualTo("/api/chat"))
                .inScenario("ollama")
                .whenScenarioStateIs("resposta-final")
                .willReturn(okJson("""
                        {
                          "model": "mock-tool-calling",
                          "created_at": "2026-11-28T00:00:01Z",
                          "message": {
                            "role": "assistant",
                            "content": "Segundo o catálogo, há 12 unidades da Caneca de cerâmica Aurora."
                          },
                          "done_reason": "stop",
                          "done": true,
                          "prompt_eval_count": 20,
                          "eval_count": 8
                        }
                        """)));
    }

    @Test
    void respondeUsandoToolDoServidorComOllamaSimulado(@TempDir Path tempDir) throws Exception {
        Path clienteJar = Path.of(
                        System.getProperty("cliente.demo.jar", "target/cliente-demo-all.jar"))
                .toAbsolutePath()
                .normalize();
        Path servidorJar = Path.of(
                        System.getProperty("mcp.server.jar", "../servidor/target/servidor-all.jar"))
                .toAbsolutePath()
                .normalize();

        assertThat(clienteJar).as("JAR do cliente deve existir").isRegularFile();
        assertThat(servidorJar).as("JAR do servidor deve existir").isRegularFile();

        Path logErro = tempDir.resolve("cliente-stderr.log");

        ProcessBuilder builder = new ProcessBuilder(
                javaExecutavel(),
                "-Dfile.encoding=UTF-8",
                "-Dstdout.encoding=UTF-8",
                "-Dstderr.encoding=UTF-8",
                "-jar",
                clienteJar.toString(),
                "Tem estoque do AUR-0001?");
        builder.environment().put("OLLAMA_BASE_URL", wireMock.baseUrl());
        builder.environment().put("OLLAMA_MODEL", "mock-tool-calling");
        builder.environment().put("OLLAMA_TIMEOUT_SECONDS", "10");
        builder.environment().put("MCP_SERVER_JAR", servidorJar.toString());
        builder.environment().put("VIACEP_BASE_URL", wireMock.baseUrl());
        builder.environment().put("MCP_LOG_EVENTS", "false");
        builder.redirectError(logErro.toFile());

        Process processo = builder.start();
        String saida = new String(processo.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        boolean terminou = processo.waitFor(45, TimeUnit.SECONDS);
        String erro = Files.readString(logErro, StandardCharsets.UTF_8);

        if (!terminou) {
            processo.destroyForcibly();
        }

        assertThat(terminou).as("stderr do cliente:\n%s", erro).isTrue();
        assertThat(processo.exitValue()).as("stderr do cliente:\n%s", erro).isZero();
        assertThat(saida).contains("12 unidades");

        // Prova que o cliente enviou o resultado da tool de volta ao "modelo".
        wireMock.verify(2, postRequestedFor(urlPathEqualTo("/api/chat")));
        wireMock.verify(postRequestedFor(urlPathEqualTo("/api/chat"))
                .withRequestBody(matchingJsonPath("$.messages[?(@.role == 'tool')]")));
        wireMock.verify(postRequestedFor(urlPathEqualTo("/api/chat"))
                .withRequestBody(containing("consultar_estoque")));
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
