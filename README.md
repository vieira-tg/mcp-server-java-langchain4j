# mcp-server-java-langchain4j

[![CI](https://github.com/vieira-tg/mcp-server-java-langchain4j/actions/workflows/ci.yml/badge.svg)](https://github.com/vieira-tg/mcp-server-java-langchain4j/actions/workflows/ci.yml)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://adoptium.net/)
[![MCP](https://img.shields.io/badge/MCP-stdio-6E56CF)](https://modelcontextprotocol.io/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

> **English summary:** A Java 21 MCP server built with LangChain4j Community (stdio, read-only
> tools) plus a LangChain4j demo client that launches the server as a subprocess and answers
> questions through a local Ollama model. The domain is a fictional store, all tool results are
> treated as untrusted data, and logs never touch stdout. Build with `mvn clean verify`; run the
> server with `java -jar servidor/target/servidor-all.jar`. See the Portuguese sections below for
> architecture, MCP Inspector, Claude Desktop/Code, Ollama and the beta-module caveats.

Servidor MCP de portfólio com domínio fictício (**Loja Aurora**), Java puro no servidor, cliente de
demonstração em LangChain4j e modelo local via Ollama. Nenhuma empresa, cliente ou segredo real.

## O que é MCP em 5 linhas

1. **MCP (Model Context Protocol)** é um protocolo aberto para conectar modelos de IA a dados e
   ferramentas externas de forma padronizada.
2. A comunicação é **JSON-RPC 2.0** entre um **cliente** (a aplicação que conversa com o modelo) e
   um **servidor** (quem expõe capacidades).
3. As primitivas principais são **tools** (ações/consultas), **resources** (dados por URI) e
   **prompts** (templates reutilizáveis).
4. O transporte pode ser **stdio** (subprocesso local, pipes) ou **HTTP** (Streamable HTTP, SSE,
   entre outros).
5. O ganho é desacoplar o modelo das integrações: a mesma tool pode ser usada por Claude Desktop,
   Claude Code, MCP Inspector ou um cliente Java.

## Arquitetura

```mermaid
flowchart LR
    U[Pessoa] -->|pergunta| CLI["cliente-demo<br/>Java + LangChain4j"]
    CLI <-->|"HTTP local<br/>(sem chave)"| OL["Ollama<br/>llama3.1:8b"]
    CLI <-->|"JSON-RPC 2.0<br/>stdin/stdout"| SRV["servidor<br/>Java puro"]
    SRV --> DADOS[("catalogo.json<br/>pedidos.json")]
    SRV -->|"HTTPS + timeout"| VC["ViaCEP"]
    SRV -.->|"logs"| ERR["stderr"]
```

O cliente é o dono do ciclo de vida do servidor: ele inicia `java -jar servidor/target/servidor-all.jar` por
`StdioMcpTransport`, faz o handshake MCP, lista as tools e as registra no `AiServices` via
`McpToolProvider`. O servidor não abre porta de rede e nunca escreve nada em `stdout` além do
JSON-RPC.

```mermaid
sequenceDiagram
    participant CLI as cliente-demo
    participant MCP as McpClient
    participant SRV as servidor stdio
    participant TOOL as FerramentasLoja
    participant EXT as ViaCEP

    CLI->>MCP: pergunta + tools
    MCP->>SRV: initialize / tools/list
    SRV-->>MCP: capabilities + 3 tools
    MCP->>SRV: tools/call consultar_cep
    SRV->>TOOL: consultarCep("01310100")
    TOOL->>EXT: GET /ws/01310100/json/
    EXT-->>TOOL: endereço ou erro
    TOOL-->>SRV: record EnderecoCep
    SRV-->>MCP: content JSON
    MCP-->>CLI: ToolExecutionResult
```

## Tools

Todas as tools são **somente leitura**, com nomes orientados à ação, parâmetros tipados e
descrições escritas para o modelo.

| Tool | Entrada | Saída | Regras |
|---|---|---|---|
| `consultar_estoque` | `sku` (`AUR-0000`) | `EstoqueProduto` | Normaliza caixa/espaços; valida formato; erro claro se não existir. |
| `buscar_pedido` | `numero` (`PED-AAAA-NNNN`) | `Pedido` | Valida formato; confere o total contra os itens com laço `for`. |
| `consultar_cep` | `cep` (8 dígitos, com ou sem hífen) | `EnderecoCep` | ViaCEP com `HttpClient`, timeout e erros controlados. |

Exemplos de chamada no Inspector:

```text
consultar_estoque  {"sku": "AUR-0001"}
buscar_pedido      {"numero": "PED-2026-0004"}
consultar_cep      {"cep": "01310-100"}
```

Dados de exemplo: 6 produtos e 4 pedidos em `servidor/src/main/resources/`. O SKU `AUR-0003` está
sem estoque de propósito.

## Stack e versões

| Item | Versão | Observação |
|---|---|---|
| Java | 21 | LTS; `--release 21`. |
| Maven | 3.9.x | Build local e CI. |
| LangChain4j (núcleo) | **1.24.0** | BOM `langchain4j-bom`. |
| `langchain4j-mcp` | **1.24.0-beta34** | Cliente MCP; versão beta gerenciada pelo BOM. |
| `langchain4j-community-mcp-server` | **1.24.0-beta34** | Servidor MCP comunitário; mesmo par. |
| `langchain4j-ollama` | **1.24.0** | Modelo local, sem chave de API. |
| Protocolo MCP | **2025-06-18** (servidor) | Cliente demo força o modo legado `2025-11-25`. |
| JUnit Jupiter | 5.14.5 | Testes. |
| WireMock | 3.13.2 | Mock determinístico da ViaCEP. |
| Jackson | 2.23.0 | Mesma linha do núcleo LangChain4j 1.24.0. |

> **Status beta e comunitário:** `langchain4j-mcp` é um cliente oficial do projeto LangChain4j, mas o
> lado **servidor** vem do módulo **comunitário** `langchain4j-community-mcp-server`, versionado como
> `-betaN`. Ele não é o SDK oficial de MCP e a API pode mudar entre releases. O par correto precisa
> casar o prefixo do núcleo (`1.24.0`) com o beta (`1.24.0-beta34`); não atualize só um dos lados.
> Limitações e alternativas: [`docs/limitacoes-e-decisoes.md`](docs/limitacoes-e-decisoes.md).

## Estrutura do repositório

```text
.
├── servidor/                  # Java puro, @Tool, stdio, JAR executável
│   ├── src/main/java/...      # main, domínio, repositórios, ViaCEP, tools
│   ├── src/main/resources/    # catalogo.json, pedidos.json, simplelogger.properties
│   └── src/test/java/...      # testes das tools, repositórios e WireMock
├── cliente-demo/              # CLI com McpClient, McpToolProvider, AiServices e Ollama
├── docs/limitacoes-e-decisoes.md
├── Dockerfile                 # build multi-stage do servidor
├── docker-compose.yml         # somente Ollama; stdio é subprocesso do cliente
├── .github/workflows/ci.yml   # build, testes e imagem Docker
├── AI_RULES.md                # regras fixas do projeto
├── ARCHITECTURE.md            # decisões e diagramas
├── CONTEXT.md                 # contexto, versões e domínio
└── CURRENT_TASK.md            # quadro de etapas
```

## Pré-requisitos

- **JDK 21** (`java -version`).
- **Maven 3.9+** (`mvn -version`).
- **Docker** (opcional, para a imagem do servidor e para o Ollama).
- **Node.js/npx** (opcional, para o MCP Inspector).
- **Ollama** (necessário apenas para o cliente-demo; o servidor e os testes não precisam dele).

## Compilar e testar

```bash
# Build completo: unitários + integração stdio
mvn clean verify
```

Saída esperada:

- `servidor/target/servidor-all.jar` — fat JAR executável do servidor.
- `cliente-demo/target/cliente-demo-all.jar` — fat JAR do cliente.
- 24 testes unitários no servidor e 2 testes de integração no cliente.

O teste `ServidorStdioIT` inicia o JAR real por stdio, lista as três tools e chama cada uma. A ViaCEP
é simulada com WireMock. O teste `ClienteDemoE2EIT` executa o JAR do cliente com um **mock da API do
Ollama** (WireMock): o primeiro `/api/chat` devolve um `tool_call`, o cliente chama o servidor MCP e
o segundo `/api/chat` devolve a resposta final. Assim o caminho completo é validado sem internet e
sem modelo baixado. A resposta com um modelo real é a validação manual descrita abaixo.

```bash
# Apenas testes unitários do servidor
mvn -pl servidor test

# Apenas a imagem Docker
docker build -t loja-aurora-mcp .
```

## Rodar o servidor

```bash
mvn -pl servidor package
java -jar servidor/target/servidor-all.jar
```

O processo fica aguardando JSON-RPC em `stdin`. Para encerrar, feche a entrada (`Ctrl+D` no
Linux/macOS, `Ctrl+Z` + Enter no Windows) ou mate o processo. **Não** há saída em `stdout` além do
protocolo; logs aparecem em `stderr`.

### MCP Inspector

```bash
npx @modelcontextprotocol/inspector java -jar servidor/target/servidor-all.jar
```

No Inspector:

1. Abra a URL exibida no terminal.
2. Confirme a conexão e clique em **List Tools**.
3. Execute `consultar_estoque` com `{"sku":"AUR-0001"}`.
4. Execute `buscar_pedido` com `{"numero":"PED-2026-0004"}`.
5. Execute `consultar_cep` com `{"cep":"01310-100"}` (requer internet).

Validação rápida pela CLI do Inspector (sem abrir o navegador):

```bash
npx @modelcontextprotocol/inspector --cli java -jar servidor/target/servidor-all.jar --method tools/list
npx @modelcontextprotocol/inspector --cli java -jar servidor/target/servidor-all.jar \
  --method tools/call --tool-name consultar_estoque --tool-arg sku=AUR-0001
```

Com Docker:

```bash
docker build -t loja-aurora-mcp .
npx @modelcontextprotocol/inspector docker run -i --rm loja-aurora-mcp
```

### Claude Desktop

Edite o arquivo de configuração do Claude Desktop:

- **Windows:** `%APPDATA%\Claude\claude_desktop_config.json`
- **macOS:** `~/Library/Application Support/Claude/claude_desktop_config.json`
- **Linux:** `~/.config/Claude/claude_desktop_config.json`

Use **caminho absoluto** para o JAR:

```json
{
  "mcpServers": {
    "loja-aurora": {
      "command": "java",
      "args": [
        "-jar",
        "C:\\caminho\\absoluto\\mcp-server-java-langchain4j\\servidor\\target\\servidor-all.jar"
      ]
    }
  }
}
```

Reinicie o Claude Desktop. As tools aparecem no ícone de ferramentas. Se o servidor não subir,
verifique se `java` está no `PATH` do aplicativo e se o caminho do JAR existe.

### Claude Code

```bash
claude mcp add loja-aurora -- java -jar /caminho/absoluto/mcp-server-java-langchain4j/servidor/target/servidor-all.jar
```

Para listar e remover:

```bash
claude mcp list
claude mcp remove loja-aurora
```

## Cliente demo com Ollama

O cliente responde perguntas usando as tools do servidor. Ele **não** precisa de chave de API; o
modelo roda no Ollama local.

### 1. Subir o Ollama

Com Docker Compose (recomendado):

```bash
docker compose up -d ollama
docker compose exec ollama ollama pull llama3.1:8b
```

Ou com uma instalação local do Ollama:

```bash
ollama serve
ollama pull llama3.1:8b
```

> O `docker-compose.yml` sobe **apenas** o Ollama. O servidor MCP usa stdio e é iniciado pelo próprio
> cliente; colocá-lo como serviço no compose mudaria o transporte demonstrado.

### 2. Compilar e executar

```bash
mvn clean package
java -jar cliente-demo/target/cliente-demo-all.jar
```

Exemplos de conversa:

```text
você> Tem estoque do AUR-0001?
loja> Sim: há 12 unidades da Caneca de cerâmica Aurora, por R$ 49,90.

você> Qual o status do pedido PED-2026-0004?
loja> O pedido está PAGO, com 2 itens e total de R$ 108,40.

você> Qual o endereço do CEP 01310-100?
loja> Avenida Paulista, Bela Vista, São Paulo/SP.
```

Também é possível fazer uma pergunta única:

```bash
java -jar cliente-demo/target/cliente-demo-all.jar "Tem estoque do AUR-0003?"
```

### Variáveis de ambiente

| Variável | Padrão | Usada por | Descrição |
|---|---|---|---|
| `OLLAMA_BASE_URL` | `http://localhost:11434` | cliente | URL do Ollama. |
| `OLLAMA_MODEL` | `llama3.1:8b` | cliente | Modelo com suporte a tool calling. |
| `OLLAMA_TIMEOUT_SECONDS` | `120` | cliente | Timeout por resposta. |
| `MCP_SERVER_JAR` | vazio | cliente | Caminho do JAR do servidor; se vazio, procura nos locais padrão. |
| `MCP_LOG_EVENTS` | `false` | cliente | Loga o tráfego JSON-RPC em stderr (diagnóstico). |
| `VIACEP_BASE_URL` | `https://viacep.com.br` | servidor | URL base da ViaCEP; útil para mock local. |
| `VIACEP_TIMEOUT_SECONDS` | `5` | servidor | Timeout da consulta de CEP (1–30). |

Copie `.env.example` como referência. O projeto **não** carrega `.env` automaticamente: exporte as
variáveis no shell, use `docker compose` ou configure a IDE. Nenhum valor é segredo.

## Docker

O `Dockerfile` é multi-stage: compila com Maven/JDK 21 e executa com JRE 21, como usuário sem
privilégios.

```bash
docker build -t loja-aurora-mcp .
docker run -i --rm loja-aurora-mcp
```

O container usa `stdin`/`stdout`; por isso `-i` é obrigatório para clientes MCP. Para testar no
Inspector, passe o comando `docker run -i --rm loja-aurora-mcp` ao Inspector.

## Testes

| Camada | O que cobre |
|---|---|
| `CatalogoRepositoryTest` | Carga do JSON, índice por SKU, duplicidade. |
| `PedidoRepositoryTest` | Carga do JSON, índice por número, duplicidade. |
| `FerramentasLojaTest` | Tools diretamente: estoque, pedido, normalização e validação. |
| `FerramentasLojaCepTest` | `consultar_cep` com WireMock: sucesso, CEP inexistente, HTTP 503. |
| `ServidorStdioIT` | Cliente `langchain4j-mcp` inicia o JAR, lista tools e executa as três. |
| `ClienteDemoE2EIT` | JAR do cliente + API do Ollama simulada: tool call, execução MCP e resposta final. |

Os testes de integração cobrem o contrato real do protocolo, incluindo schema das tools,
serialização dos records e o laço de tool calling do `AiServices`.

### Validação manual

As integrações que dependem de modelo local, interface gráfica ou clientes externos **não** são
executadas pelo CI. Elas serão validadas manualmente e registradas em
[`docs/validacao-manual.md`](docs/validacao-manual.md), que contém:

- roteiro do Inspector web e da CLI;
- conversa real com `llama3.1:8b` no Ollama, incluindo estoque, pedido, CEP e erros;
- configuração do Claude Desktop e do Claude Code;
- execução do container Docker;
- teste da ViaCEP real e de indisponibilidade;
- tabela de registro com data, ambiente, resultado e evidência.

O teste E2E automatizado usa um mock da API do Ollama e cobre o caminho determinístico. A resposta
com um modelo real é uma validação manual porque depende do download do modelo e da qualidade do
tool calling de cada modelo.

## Segurança e limites

- **Somente leitura:** nenhuma tool altera dados.
- **Dados não confiáveis:** argumentos e resultados são tratados como dados, nunca como instruções.
  Entradas são validadas por formato e tamanho; erros não vazam stack trace ou corpo bruto.
- **stdio local:** sem autenticação, TLS ou múltiplos clientes. É o modelo esperado para um servidor
  iniciado pelo cliente.
- **HTTP não usado:** o módulo comunitário 1.24.0-beta34 também oferece um transporte HTTP
  stateless, mas ele não é exposto neste projeto e não deve ser colocado em rede sem autenticação.
- **ViaCEP:** dependência pública externa; indisponibilidade ou rate limit afetam apenas
  `consultar_cep`.
- **Domínio fictício:** produtos, pedidos, clientes e CEPs de exemplo não representam pessoas reais.

## Comparação com o projeto irmão Spring AI

O repositório irmão [`mcp-server-java-springai`](https://github.com/vieira-tg/mcp-server-java-springai)
e o comparativo [`spring-ai-vs-langchain4j`](https://github.com/vieira-tg/spring-ai-vs-langchain4j)
complementam este estudo. A tabela compara as **stacks**; o README do projeto irmão ainda está em
construção.

| Critério | `mcp-server-java-langchain4j` (este) | `mcp-server-java-springai` |
|---|---|---|
| Stack | Java puro + LangChain4j Community | Spring Boot + Spring AI |
| Transportes | **stdio** (foco); HTTP stateless disponível no módulo, não usado | stdio, SSE (legado), Streamable HTTP, stateless |
| Primitivas | **tools** (foco); resources e prompts suportados pelo módulo, não expostos | tools, resources, prompts e completion |
| Esforço de montagem | Baixo/médio: `main` explícita, sem auto-configuração | Baixo: starters e auto-configuração do Spring Boot |
| Maturidade do lado servidor | **Beta comunitário** (`1.24.0-beta34`) | Starter oficial do Spring AI (estável) |
| Melhor para | Demonstrar LangChain4j, JAR único e stdio | Aplicações Spring Boot, HTTP e múltiplos clientes |
| Pontos de atenção | API beta, sem ping/sampling/elicitation, docs oficiais podem atrasar | Peso do Spring, configuração de segurança no HTTP |

## Limitações e decisões

O documento [`docs/limitacoes-e-decisoes.md`](docs/limitacoes-e-decisoes.md) registra:

- o que foi lido no código-fonte e nos BOMs antes de fixar as versões;
- quais primitivas e transportes a versão `1.24.0-beta34` realmente oferece;
- a divergência entre a documentação oficial e o transporte HTTP presente no código;
- por que não há serviço de servidor no `docker-compose.yml`;
- quando trocar para o SDK Java oficial de MCP ou para o Spring AI.

## Licença

[MIT](LICENSE) © 2026 Tiago Gonçalves Vieira.
