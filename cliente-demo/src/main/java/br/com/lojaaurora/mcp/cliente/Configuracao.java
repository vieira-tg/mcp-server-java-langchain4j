package br.com.lojaaurora.mcp.cliente;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

/**
 * Configuração do cliente de demonstração, carregada de variáveis de ambiente.
 *
 * <p>Não há leitura automática de arquivo {@code .env}; o processo precisa receber as variáveis do
 * ambiente. Os padrões são seguros para desenvolvimento local e nenhum valor é segredo.
 *
 * @param ollamaBaseUrl URL do Ollama local
 * @param ollamaModel nome do modelo com suporte a tool calling
 * @param ollamaTimeout tempo máximo de cada resposta do modelo
 * @param servidorJar caminho absoluto do JAR executável do servidor
 * @param logEventsMcp indica se o tráfego JSON-RPC deve ser logado em stderr
 */
public record Configuracao(
        URI ollamaBaseUrl,
        String ollamaModel,
        Duration ollamaTimeout,
        Path servidorJar,
        boolean logEventsMcp) {

    /**
     * Valida os valores recebidos.
     */
    public Configuracao {
        Objects.requireNonNull(ollamaBaseUrl, "ollamaBaseUrl");
        Objects.requireNonNull(ollamaModel, "ollamaModel");
        Objects.requireNonNull(ollamaTimeout, "ollamaTimeout");
        Objects.requireNonNull(servidorJar, "servidorJar");

        String esquema = ollamaBaseUrl.getScheme() == null
                ? "" : ollamaBaseUrl.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(esquema) && !"https".equals(esquema)) {
            throw new IllegalArgumentException("OLLAMA_BASE_URL deve usar http ou https.");
        }
        if (ollamaModel.isBlank()) {
            throw new IllegalArgumentException("OLLAMA_MODEL não pode ser vazio.");
        }
        if (ollamaTimeout.isZero() || ollamaTimeout.isNegative()) {
            throw new IllegalArgumentException("OLLAMA_TIMEOUT_SECONDS deve ser positivo.");
        }
        if (!Files.isRegularFile(servidorJar)) {
            throw new IllegalStateException(
                    "JAR do servidor não encontrado em " + servidorJar
                            + ". Rode 'mvn -pl servidor package' ou defina MCP_SERVER_JAR.");
        }
    }

    /**
     * Carrega a configuração do ambiente.
     *
     * @return configuração validada
     */
    public static Configuracao carregar() {
        String baseUrl = valor("OLLAMA_BASE_URL", "http://localhost:11434");
        // Remove barra final para evitar URLs com "//" no cliente HTTP do Ollama.
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        String modelo = valor("OLLAMA_MODEL", "llama3.1:8b");
        int timeoutSegundos = lerInteiro("OLLAMA_TIMEOUT_SECONDS", 120, 1, 600);
        boolean logEvents = Boolean.parseBoolean(valor("MCP_LOG_EVENTS", "false"));

        return new Configuracao(
                URI.create(baseUrl),
                modelo,
                Duration.ofSeconds(timeoutSegundos),
                localizarServidorJar(),
                logEvents);
    }

    /**
     * Localiza o JAR do servidor na ordem: variável de ambiente, execução pela raiz do repositório
     * e execução de dentro do módulo {@code cliente-demo}.
     *
     * @return caminho absoluto do JAR existente
     */
    public static Path localizarServidorJar() {
        String configurado = System.getenv("MCP_SERVER_JAR");
        if (configurado != null && !configurado.isBlank()) {
            Path caminho = Path.of(configurado.trim()).toAbsolutePath().normalize();
            if (!Files.isRegularFile(caminho)) {
                throw new IllegalStateException(
                        "MCP_SERVER_JAR aponta para um arquivo inexistente: " + caminho);
            }
            return caminho;
        }

        String[] candidatos = {
                "servidor/target/servidor-all.jar",
                "../servidor/target/servidor-all.jar"
        };

        // Laço explícito: a ordem dos candidatos importa para funcionar na raiz e no módulo.
        for (String candidato : candidatos) {
            Path caminho = Path.of(candidato).toAbsolutePath().normalize();
            if (Files.isRegularFile(caminho)) {
                return caminho;
            }
        }

        throw new IllegalStateException(
                "JAR do servidor não encontrado. Rode 'mvn -pl servidor package' ou defina MCP_SERVER_JAR.");
    }

    /**
     * Lê uma variável de ambiente com valor padrão.
     */
    private static String valor(String nome, String padrao) {
        String bruto = System.getenv(nome);
        if (bruto == null || bruto.isBlank()) {
            return padrao;
        }
        return bruto.trim();
    }

    /**
     * Lê um inteiro de variável de ambiente, validando faixa.
     */
    private static int lerInteiro(String nome, int padrao, int minimo, int maximo) {
        String bruto = System.getenv(nome);
        if (bruto == null || bruto.isBlank()) {
            return padrao;
        }

        try {
            int valor = Integer.parseInt(bruto.trim());
            if (valor < minimo || valor > maximo) {
                throw new IllegalArgumentException(
                        "A variável " + nome + " deve estar entre " + minimo + " e " + maximo + ".");
            }
            return valor;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("A variável " + nome + " deve ser um número inteiro.", e);
        }
    }
}
