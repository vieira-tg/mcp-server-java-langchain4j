package br.com.lojaaurora.mcp.servidor.tools;

import br.com.lojaaurora.mcp.servidor.cep.CepNaoEncontradoException;
import br.com.lojaaurora.mcp.servidor.cep.ViaCepClient;
import br.com.lojaaurora.mcp.servidor.cep.ViaCepException;
import br.com.lojaaurora.mcp.servidor.dados.CatalogoRepository;
import br.com.lojaaurora.mcp.servidor.dados.PedidoRepository;
import br.com.lojaaurora.mcp.servidor.dominio.EnderecoCep;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FerramentasLojaCepTest {

    private static WireMockServer wireMock;
    private FerramentasLoja ferramentas;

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
    void preparar() {
        wireMock.resetAll();
        ViaCepClient cep = new ViaCepClient(
                URI.create(wireMock.baseUrl()), Duration.ofSeconds(2));
        ferramentas = new FerramentasLoja(
                CatalogoRepository.carregarDoClasspath(),
                PedidoRepository.carregarDoClasspath(),
                cep);
    }

    @Test
    void consultaCepComSucesso() {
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

        EnderecoCep endereco = ferramentas.consultarCep("01310-100");

        assertThat(endereco.cep()).isEqualTo("01310100");
        assertThat(endereco.logradouro()).isEqualTo("Avenida Paulista");
        assertThat(endereco.bairro()).isEqualTo("Bela Vista");
        assertThat(endereco.cidade()).isEqualTo("São Paulo");
        assertThat(endereco.uf()).isEqualTo("SP");
        wireMock.verify(1, getRequestedFor(urlEqualTo("/ws/01310100/json/")));
    }

    @Test
    void informaCepInexistente() {
        wireMock.stubFor(get(urlEqualTo("/ws/99999999/json/"))
                .willReturn(okJson("{\"erro\": true}")));

        assertThatThrownBy(() -> ferramentas.consultarCep("99999-999"))
                .isInstanceOf(CepNaoEncontradoException.class)
                .hasMessageContaining("não encontrado");
    }

    @Test
    void trataErroHttpSemVazarCorpo() {
        wireMock.stubFor(get(urlEqualTo("/ws/01310100/json/"))
                .willReturn(aResponse()
                        .withStatus(503)
                        .withBody("detalhe interno que não deve chegar ao modelo")));

        assertThatThrownBy(() -> ferramentas.consultarCep("01310100"))
                .isInstanceOf(ViaCepException.class)
                .hasMessageContaining("HTTP 503")
                .hasMessageNotContaining("detalhe interno");
    }

    @Test
    void naoChamaApiQuandoCepEInvalido() {
        assertThatThrownBy(() -> ferramentas.consultarCep("123"))
                .isInstanceOf(IllegalArgumentException.class);

        wireMock.verify(0, getRequestedFor(urlEqualTo("/ws/123/json/")));
    }
}
