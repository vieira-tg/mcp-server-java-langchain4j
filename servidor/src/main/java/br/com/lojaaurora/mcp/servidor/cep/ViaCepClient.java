package br.com.lojaaurora.mcp.servidor.cep;

import br.com.lojaaurora.mcp.servidor.dominio.EnderecoCep;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

/**
 * Cliente HTTP da API pública ViaCEP.
 *
 * <p>Usa {@link HttpClient} do JDK, com timeout de conexão e de requisição. A URL base é
 * configurável para permitir testes com WireMock sem chamadas externas.
 */
public final class ViaCepClient {

    private static final Logger LOG = LoggerFactory.getLogger(ViaCepClient.class);
    private static final String CAMINHO_CEP = "/ws/%s/json/";

    private final URI baseUri;
    private final Duration timeout;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    /**
     * Cria o cliente com a URL base e o timeout informados.
     *
     * @param baseUri URL base da ViaCEP, por exemplo {@code https://viacep.com.br}
     * @param timeout tempo máximo de conexão e de resposta
     */
    public ViaCepClient(URI baseUri, Duration timeout) {
        this(
                baseUri,
                timeout,
                HttpClient.newBuilder().connectTimeout(timeout).build(),
                new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false));
    }

    /**
     * Construtor usado em testes para injetar um {@link HttpClient} controlado.
     *
     * @param baseUri URL base
     * @param timeout timeout de requisição
     * @param httpClient cliente HTTP
     * @param objectMapper desserializador JSON
     */
    ViaCepClient(URI baseUri, Duration timeout, HttpClient httpClient, ObjectMapper objectMapper) {
        this.baseUri = Objects.requireNonNull(baseUri, "baseUri");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");

        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Timeout deve ser positivo");
        }
        if (!"http".equalsIgnoreCase(baseUri.getScheme()) && !"https".equalsIgnoreCase(baseUri.getScheme())) {
            throw new IllegalArgumentException("URL da ViaCEP deve usar http ou https");
        }
    }

    /**
     * Consulta um CEP brasileiro de oito dígitos.
     *
     * @param cep CEP somente com dígitos
     * @return endereço retornado pela ViaCEP
     * @throws CepNaoEncontradoException se a API indicar que o CEP não existe
     * @throws ViaCepException se houver falha de rede, HTTP ou resposta inválida
     */
    public EnderecoCep consultar(String cep) {
        Objects.requireNonNull(cep, "cep");

        if (!cep.matches("\\d{8}")) {
            throw new IllegalArgumentException("CEP deve conter exatamente 8 dígitos");
        }

        String url = montarUrl(cep);
        HttpRequest requisicao = HttpRequest.newBuilder(URI.create(url))
                .timeout(timeout)
                .header("Accept", "application/json")
                .header("User-Agent", "loja-aurora-mcp/1.0")
                .GET()
                .build();

        try {
            HttpResponse<String> resposta = httpClient.send(
                    requisicao, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (resposta.statusCode() != 200) {
                // Log sem corpo bruto e sem dados pessoais; o modelo recebe apenas o status.
                LOG.warn("ViaCEP respondeu HTTP {} para consulta de CEP", resposta.statusCode());
                throw new ViaCepException("A consulta de CEP falhou (HTTP " + resposta.statusCode() + ").");
            }

            RespostaViaCep dados = objectMapper.readValue(resposta.body(), RespostaViaCep.class);

            // ViaCEP sinaliza CEP inexistente no corpo, não no status HTTP.
            if (Boolean.TRUE.equals(dados.erro())) {
                throw new CepNaoEncontradoException(cep);
            }

            if (dados.cep() == null || dados.cep().isBlank() || dados.localidade() == null || dados.uf() == null) {
                throw new ViaCepException("A ViaCEP retornou uma resposta incompleta para o CEP informado.");
            }

            return new EnderecoCep(
                    cep,
                    dados.logradouro(),
                    dados.complemento(),
                    dados.bairro(),
                    dados.localidade(),
                    dados.uf());
        } catch (InterruptedException e) {
            // Preserva o sinal de interrupção para quem controla a thread.
            Thread.currentThread().interrupt();
            throw new ViaCepException("A consulta de CEP foi interrompida.", e);
        } catch (IOException e) {
            throw new ViaCepException("Não foi possível consultar a ViaCEP. Tente novamente mais tarde.", e);
        }
    }

    /**
     * Monta a URL da API sem depender de barra final na configuração.
     */
    private String montarUrl(String cep) {
        String base = baseUri.toString();
        // remove apenas a barra final para evitar "//ws/..." na URL.
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + CAMINHO_CEP.formatted(cep);
    }
}
