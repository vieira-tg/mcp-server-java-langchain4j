package br.com.lojaaurora.mcp.cliente;

import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.stdio.StdioMcpTransport;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.service.AiServices;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Cliente de demonstração da Loja Aurora.
 *
 * <p>Inicia o servidor MCP como subprocesso via stdio, registra as tools no {@link AiServices} e
 * conversa com um modelo local no Ollama. Se receber uma pergunta como argumento, responde uma vez
 * e encerra; sem argumentos, abre um laço interativo.
 */
public final class ClienteDemoMain {

    private static final Logger LOG = LoggerFactory.getLogger(ClienteDemoMain.class);

    private ClienteDemoMain() {
        // Classe de entrada: não deve ser instanciada.
    }

    /**
     * Inicia o cliente, o servidor MCP e o modelo local.
     *
     * @param args pergunta única opcional; vazio para modo interativo
     * @throws Exception se a inicialização falhar
     */
    public static void main(String[] args) throws Exception {
        Configuracao configuracao = Configuracao.carregar();

        StdioMcpTransport transporte = new StdioMcpTransport.Builder()
                .command(List.of(javaExecutavel(), "-jar", configuracao.servidorJar().toString()))
                .logEvents(configuracao.logEventsMcp())
                .build();

        // O servidor comunitário não implementa ping; desligar o health check evita reconexões falsas.
        try (McpClient mcpClient = new DefaultMcpClient.Builder()
                .transport(transporte)
                .clientName("loja-aurora-cliente-demo")
                .clientVersion("1.0.0")
                // Força o modo legado e evita a sondagem do protocolo moderno não suportado.
                .protocolVersion("2025-11-25")
                .autoHealthCheck(false)
                .build()) {

            McpToolProvider provedorDeTools = McpToolProvider.builder()
                    .mcpClients(mcpClient)
                    .build();

            OllamaChatModel modelo = OllamaChatModel.builder()
                    .baseUrl(configuracao.ollamaBaseUrl().toString())
                    .modelName(configuracao.ollamaModel())
                    .timeout(configuracao.ollamaTimeout())
                    .temperature(0.2)
                    .build();

            AssistenteLoja assistente = AiServices.builder(AssistenteLoja.class)
                    .chatModel(modelo)
                    .toolProvider(provedorDeTools)
                    .build();

            List<ToolSpecification> tools = mcpClient.listTools();
            LOG.info("Servidor MCP conectado. Tools disponíveis: {}", nomesDasTools(tools));
            LOG.info("Modelo Ollama: {} em {}", configuracao.ollamaModel(), configuracao.ollamaBaseUrl());

            if (args.length > 0) {
                responderUmaVez(assistente, String.join(" ", args));
            } else {
                abrirLoopInterativo(assistente);
            }
        }
    }

    /**
     * Responde uma única pergunta e imprime o resultado em stdout.
     */
    private static void responderUmaVez(AssistenteLoja assistente, String pergunta) {
        String resposta = assistente.responder(pergunta);
        System.out.println(resposta);
    }

    /**
     * Abre um laço de conversa no terminal.
     */
    private static void abrirLoopInterativo(AssistenteLoja assistente) throws IOException {
        BufferedReader leitor = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8));

        System.out.println("Loja Aurora — digite sua pergunta ou 'sair' para encerrar.");
        System.out.println("Exemplos: 'Tem estoque do AUR-0001?' | 'Qual o status do PED-2026-0004?'");

        // Laço explícito: cada linha é uma pergunta independente; não há histórico persistente.
        while (true) {
            System.out.print("você> ");
            System.out.flush();

            String linha = leitor.readLine();
            if (linha == null || "sair".equalsIgnoreCase(linha) || "exit".equalsIgnoreCase(linha)) {
                break;
            }
            if (linha.isBlank()) {
                continue;
            }

            try {
                String resposta = assistente.responder(linha);
                System.out.println("loja> " + resposta);
            } catch (RuntimeException e) {
                // Não imprime stack trace: a mensagem pode conter dados da conversa.
                LOG.error("Falha ao responder a pergunta: {}", e.getMessage());
                System.out.println("loja> Não consegui responder agora. Verifique se o Ollama está ativo.");
            }
        }
    }

    /**
     * Monta a lista de nomes de tools para o log de inicialização.
     */
    private static String nomesDasTools(List<ToolSpecification> tools) {
        StringBuilder nomes = new StringBuilder();

        // Laço explícito: mantém a ordem devolvida pelo servidor e evita streams na lógica.
        for (ToolSpecification tool : tools) {
            if (nomes.length() > 0) {
                nomes.append(", ");
            }
            nomes.append(tool.name());
        }
        return nomes.toString();
    }

    /**
     * Resolve o executável Java da JVM atual, com extensão no Windows.
     */
    private static String javaExecutavel() {
        String sistema = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String nome = sistema.contains("win") ? "java.exe" : "java";
        return java.nio.file.Path.of(System.getProperty("java.home"), "bin", nome).toString();
    }
}
