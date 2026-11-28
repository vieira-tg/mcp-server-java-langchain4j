# Arquitetura

## Visão geral

O repositório tem dois módulos Maven independentes em tempo de execução, mas construídos juntos:

1. **`servidor/`** — processo Java puro, sem Spring, que expõe três tools MCP somente leitura por
   stdio. Usa `langchain4j-community-mcp-server` para transformar métodos `@Tool` em tools MCP e
   `StdioMcpServerTransport` para falar JSON-RPC em `stdin`/`stdout`.
2. **`cliente-demo/`** — aplicação de linha de comando que usa `langchain4j-mcp` (`DefaultMcpClient`
   + `StdioMcpTransport`) para iniciar o JAR do servidor como subprocesso, `McpToolProvider` para
   registrar as tools e `AiServices` + `OllamaChatModel` para conversar com um modelo local.

O cliente é o dono do ciclo de vida do servidor: ele inicia o processo, faz o handshake MCP, lista as
tools, executa as chamadas e encerra o subprocesso ao sair. O servidor nunca abre porta de rede e não
depende do cliente para saber o que expor.

```mermaid
flowchart LR
    U[Pessoa] -->|pergunta| CLI[cliente-demo<br/>CLI Java]
    CLI -->|AiServices| OLLAMA[Ollama local<br/>sem chave de API]
    CLI -->|McpToolProvider| MCP[MCP Client<br/>langchain4j-mcp]
    MCP -->|JSON-RPC 2.0<br/>stdin/stdout| SRV[servidor<br/>Java puro]
    SRV --> CAT[(catalogo.json)]
    SRV --> PED[(pedidos.json)]
    SRV -->|HTTPS| VIACEP[ViaCEP]
    SRV -->|logs| ERR[stderr]
```

## Componentes do servidor

| Componente | Responsabilidade |
|---|---|
| `ServidorMcpMain` | Monta `McpServer`, registra `McpImplementation` e inicia `StdioMcpServerTransport`. |
| `FerramentasLoja` | Três métodos `@Tool` com `@P`: `consultar_estoque`, `buscar_pedido`, `consultar_cep`. |
| `CatalogoRepository` | Carrega `catalogo.json` do classpath e indexa por SKU. |
| `PedidoRepository` | Carrega `pedidos.json` do classpath e indexa por número. |
| `ViaCepClient` | Cliente HTTP com `java.net.http.HttpClient`, timeout e tratamento de erro. |
| Domínio (`Produto`, `ItemPedido`, `Pedido`, `EnderecoCep`) | Records imutáveis usados como contrato das tools. |

### Fluxo de uma chamada

```mermaid
sequenceDiagram
    participant CLI as cliente-demo
    participant MCP as McpClient
    participant SRV as servidor stdio
    participant TOOL as FerramentasLoja
    participant EXT as ViaCEP

    CLI->>MCP: initialize
    MCP->>SRV: JSON-RPC initialize
    SRV-->>MCP: capabilities (tools)
    CLI->>MCP: tools/list
    MCP->>SRV: tools/list
    SRV-->>MCP: 3 tools
    CLI->>MCP: tools/call consultar_estoque
    MCP->>SRV: tools/call
    SRV->>TOOL: consultarEstoque(sku)
    TOOL-->>SRV: record EstoqueProduto
    SRV-->>MCP: content JSON
    MCP-->>CLI: ToolExecutionResult
```

## Decisões arquiteturais

### Java puro no servidor

O servidor não usa Spring. Isso mantém o JAR pequeno, o tempo de inicialização baixo e o modelo de
execução previsível para um subprocesso stdio. A montagem é explícita em uma classe `main`.

### Um único JAR executável

O `maven-shade-plugin` gera `servidor/target/servidor-all.jar` com `Main-Class` e todas as dependências.
O cliente e o MCP Inspector podem executá-lo com `java -jar`. O Dockerfile usa o mesmo artefato.

### Logs exclusivamente em stderr

No transporte stdio, `stdout` é o canal JSON-RPC. O projeto usa `slf4j-simple` configurado para
`System.err` e não imprime nada em `System.out` fora do transporte. Essa é uma regra fixa em
`AI_RULES.md`.

### Dados em memória carregados de JSON

`catalogo.json` e `pedidos.json` ficam em `servidor/src/main/resources` e são lidos uma vez na
subida. O repositório é somente leitura; não há banco, cache externo ou escrita. A carga usa laços
`for` explícitos e valida duplicidades para falhar cedo.

### CEP via ViaCEP

`consultar_cep` chama a API pública `https://viacep.com.br` com `HttpClient`, timeout de conexão e de
requisição. A URL base pode ser trocada por `VIACEP_BASE_URL`, o que permite testar com WireMock sem
tocar a internet. Erros de rede, HTTP e CEP inexistente viram mensagens claras, sem vazar corpo bruto
ou stack trace para o modelo.

### Cliente demo com Ollama local

O cliente usa `OllamaChatModel` e `AiServices` com `McpToolProvider`. Não há chave de API. O modelo
precisa suportar tool calling; o padrão documentado é `llama3.1:8b`. O cliente inicia o servidor com
`StdioMcpTransport` apontando para o JAR local ou para o caminho definido em `MCP_SERVER_JAR`.

## Limites conhecidos

- `langchain4j-community-mcp-server` é um módulo **comunitário beta**, não o SDK oficial. A API pode
  mudar entre versões `-betaN`.
- O transporte usado é stdio; não há autenticação, TLS nem múltiplos clientes concorrentes nesse
  modo. O módulo também oferece um transporte HTTP stateless, mas ele não é usado aqui.
- O servidor implementa `initialize`, `tools/list`, `tools/call`, `resources/list`,
  `resources/read`, `prompts/list` e `prompts/get`. Não implementa sampling, elicitation, roots,
  logging, progress nem completion.
- O servidor anuncia por padrão o protocolo MCP `2025-06-18`; o cliente força o modo legado
  `2025-11-25` para evitar a sondagem do protocolo moderno `2026-07-28`.

Detalhes e alternativas estão em [`docs/limitacoes-e-decisoes.md`](docs/limitacoes-e-decisoes.md).
