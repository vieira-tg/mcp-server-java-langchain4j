package br.com.lojaaurora.mcp.servidor;

import br.com.lojaaurora.mcp.servidor.tools.FerramentasLoja;
import dev.langchain4j.community.mcp.server.McpServer;
import dev.langchain4j.community.mcp.server.transport.StdioMcpServerTransport;
import dev.langchain4j.mcp.protocol.McpImplementation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Ponto de entrada do servidor MCP da Loja Aurora.
 *
 * <p>O processo fala JSON-RPC em {@code stdin}/{@code stdout} e usa {@code stderr} para logs. Não
 * abre porta de rede e não usa Spring.
 */
public final class ServidorMcpMain {

    private static final Logger LOG = LoggerFactory.getLogger(ServidorMcpMain.class);
    private static final String NOME_SERVIDOR = "loja-aurora-mcp";

    private ServidorMcpMain() {
        // Classe de entrada: não deve ser instanciada.
    }

    /**
     * Inicia o servidor stdio e bloqueia até o cliente fechar a entrada.
     *
     * @param args não utilizados
     * @throws Exception se o servidor não puder ser iniciado
     */
    public static void main(String[] args) throws Exception {
        FerramentasLoja ferramentas = FerramentasLoja.criar();

        McpImplementation informacoes = new McpImplementation();
        informacoes.setName(NOME_SERVIDOR);
        informacoes.setVersion(versao());

        McpServer servidor = McpServer.builder()
                .tools(List.of(ferramentas))
                .serverInfo(informacoes)
                .build();

        // O try-with-resources encerra o dispatcher quando o cliente fecha o stdin.
        try (StdioMcpServerTransport transporte =
                     new StdioMcpServerTransport(System.in, System.out, servidor)) {
            LOG.info("Servidor MCP '{}' v{} iniciado via stdio; stdout reservado ao JSON-RPC.",
                    informacoes.getName(), informacoes.getVersion());
            transporte.awaitClose();
        }

        LOG.info("Servidor MCP encerrado.");
    }

    /**
     * Lê a versão do manifesto do JAR, com fallback para execução fora do empacotamento.
     */
    private static String versao() {
        String versao = ServidorMcpMain.class.getPackage().getImplementationVersion();
        if (versao == null || versao.isBlank()) {
            return "dev";
        }
        return versao;
    }
}
