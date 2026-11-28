package br.com.lojaaurora.mcp.servidor.dados;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;

/**
 * Leitor de JSON do classpath usado pelos repositórios em memória.
 *
 * <p>A leitura é feita uma única vez na subida do servidor. Não há recarga em tempo de execução.
 */
final class JsonClasspath {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            // A ViaCEP e o catálogo podem ganhar campos novos; ignorar desconhecidos evita quebra.
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private JsonClasspath() {
        // Classe utilitária: não deve ser instanciada.
    }

    /**
     * Lê um recurso JSON do classpath e converte para o tipo informado.
     *
     * @param caminho caminho absoluto dentro do classpath, por exemplo {@code /catalogo.json}
     * @param tipo tipo alvo da desserialização
     * @param <T> tipo de retorno
     * @return conteúdo desserializado
     * @throws IOException se o recurso não existir ou o JSON for inválido
     */
    static <T> T ler(String caminho, TypeReference<T> tipo) throws IOException {
        try (InputStream entrada = JsonClasspath.class.getResourceAsStream(caminho)) {
            if (entrada == null) {
                throw new IOException("Recurso não encontrado no classpath: " + caminho);
            }
            return MAPPER.readValue(entrada, tipo);
        }
    }
}
