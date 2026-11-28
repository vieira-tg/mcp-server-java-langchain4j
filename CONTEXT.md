# CONTEXT.md — contexto do projeto

## Objetivo

Repositório público de portfólio que demonstra, de ponta a ponta, um servidor MCP em Java com
LangChain4j e um cliente LangChain4j que consome esse servidor. O domínio é uma loja fictícia,
genérica e sem relação com empresa ou cliente real.

## Domínio

**Loja Aurora** vende produtos artesanais. Os dados são fictícios e ficam em memória, carregados de
JSON na subida do servidor.

- Catálogo: SKUs no formato `AUR-0001`.
- Pedidos: números no formato `PED-2026-0001`.
- CEP: consulta real à API pública ViaCEP, sem chave.

## Tools

| Tool | Argumento | Retorno | Observação |
|---|---|---|---|
| `consultar_estoque` | `sku` | `EstoqueProduto` | Somente leitura; valida formato e existência. |
| `buscar_pedido` | `numero` | `Pedido` | Somente leitura; devolve itens e total. |
| `consultar_cep` | `cep` | `EnderecoCep` | ViaCEP com timeout; testável com WireMock. |

## Stack e versões

| Item | Versão | Por quê |
|---|---|---|
| Java | 21 | LTS e exigência do projeto. |
| LangChain4j | 1.24.0 | Núcleo estável mais recente compatível com o beta da comunidade. |
| `langchain4j-mcp` | 1.24.0-beta34 | Módulo beta versionado junto do núcleo 1.24.0. |
| `langchain4j-community-mcp-server` | 1.24.0-beta34 | Servidor MCP comunitário; mesmo par de versões. |
| `langchain4j-ollama` | 1.24.0 | Modelo local sem chave de API. |
| Maven | 3.9.16 (local) / 3.9.x no CI | Build reproduzível. |
| JUnit Jupiter | 5.14.5 | Testes unitários e de integração. |
| WireMock | 3.13.2 | Simulação determinística da ViaCEP. |
| Jackson | 2.23.0 | Mesma linha usada pelo núcleo LangChain4j 1.24.0. |

> O par de versões foi conferido no Maven Central em novembro de 2026. O BOM do núcleo 1.24.0
> aponta `langchain4j.beta.version=1.24.0-beta34`, e o BOM da comunidade 1.24.0-beta34 publica o
> servidor MCP. Não misture o núcleo 1.24.1 com o servidor 1.24.0-beta34 sem revalidar.

## Decisões já tomadas

- Servidor sem Spring, com `main` explícita e JAR sombreado.
- stdio como único transporte do servidor neste projeto.
- Logs em stderr; stdout exclusivo do JSON-RPC.
- Tools somente leitura e records como contrato.
- Dados fictícios em JSON no classpath.
- Cliente demo usa Ollama local e inicia o servidor como subprocesso.
- Nenhum segredo no repositório; configuração por variáveis de ambiente.
- Documentação em português, com resumo em inglês no README.

## Links úteis

- LangChain4j: <https://docs.langchain4j.dev/>
- Guia de servidor stdio: <https://docs.langchain4j.dev/tutorials/mcp-stdio-server>
- Módulo comunitário: <https://github.com/langchain4j/langchain4j-community/tree/main/mcp/langchain4j-community-mcp-server>
- Protocolo MCP: <https://modelcontextprotocol.io/>
- ViaCEP: <https://viacep.com.br/>
- Projeto irmão: <https://github.com/vieira-tg/mcp-server-java-springai>
- Comparativo: <https://github.com/vieira-tg/spring-ai-vs-langchain4j>

## Estado atual

Ver `CURRENT_TASK.md`. A entrega só é considerada pronta quando `mvn verify` passa, o CI está verde,
o servidor funciona no MCP Inspector e o cliente responde com Ollama.
