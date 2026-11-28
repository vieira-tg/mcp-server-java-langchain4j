# Validação manual

Este documento define o roteiro dos testes que **não** são executados pelo `mvn verify` nem pelo CI.
Eles dependem de modelo local, interface gráfica ou clientes externos e devem ser executados por uma
pessoa, com o resultado registrado no final.

## 1. O que é automatizado e o que é manual

### Automatizado (CI e `mvn clean verify`)

- Carga de `catalogo.json` e `pedidos.json`.
- Validação e comportamento das três tools diretamente.
- `consultar_cep` com WireMock (sucesso, CEP inexistente e HTTP 503).
- Integração real por stdio: o cliente LangChain4j inicia o JAR do servidor, lista as tools e executa
  cada uma.
- Tool calling do cliente com um mock da API do Ollama (`ClienteDemoE2EIT`).
- Build do JAR executável e build da imagem Docker.

### Manual

- Inspector pela CLI e pela interface web.
- Conversa real com um modelo no Ollama local.
- Claude Desktop.
- Claude Code.
- Consulta real à ViaCEP e comportamento em indisponibilidade da API.
- Execução do container com entrada interativa.

> Os testes manuais não bloqueiam o CI. Eles fecham a validação de integração do projeto e devem ser
> registrados na seção 9.

## 2. Pré-requisitos

- JDK 21 (`java -version`).
- Maven 3.9+ (`mvn -version`).
- Node.js/npx para o MCP Inspector.
- Docker (para o Ollama e para a imagem do servidor).
- Ollama local **ou** o serviço `ollama` do `docker-compose.yml`.
- Pelo menos 8 GB livres para a imagem do Ollama e o modelo `llama3.1:8b` (modelos menores reduzem
  o requisito e podem ser usados com `OLLAMA_MODEL`).
- Acesso à internet para a ViaCEP e para baixar a imagem/modelo.

Antes de começar, confirme que a base automatizada está verde:

```bash
mvn clean verify
```

## 3. Roteiro A — MCP Inspector pela CLI

Objetivo: confirmar handshake, schema e execução das tools sem interface gráfica.

```bash
npx @modelcontextprotocol/inspector --cli java -jar servidor/target/servidor-all.jar --method tools/list
npx @modelcontextprotocol/inspector --cli java -jar servidor/target/servidor-all.jar \
  --method tools/call --tool-name consultar_estoque --tool-arg sku=AUR-0001
npx @modelcontextprotocol/inspector --cli java -jar servidor/target/servidor-all.jar \
  --method tools/call --tool-name buscar_pedido --tool-arg numero=PED-2026-0004
npx @modelcontextprotocol/inspector --cli java -jar servidor/target/servidor-all.jar \
  --method tools/call --tool-name consultar_cep --tool-arg cep=01310-100
```

Critérios de aprovação:

- `tools/list` retorna `consultar_estoque`, `buscar_pedido` e `consultar_cep`.
- Os parâmetros aparecem como `sku`, `numero` e `cep` (não `arg0`/`arg1`).
- Estoque de `AUR-0001` retorna 12 unidades e preço 49,90.
- Pedido `PED-2026-0004` retorna status `PAGO` e total 108,40.
- CEP `01310-100` retorna Avenida Paulista, Bela Vista, São Paulo/SP.
- Nenhuma linha de log aparece no `stdout`; logs vão para `stderr`.

## 4. Roteiro B — MCP Inspector na interface web

```bash
npx @modelcontextprotocol/inspector java -jar servidor/target/servidor-all.jar
```

1. Abra a URL exibida no terminal.
2. Confirme que o servidor conectou.
3. Clique em **List Tools** e confira as três tools.
4. Execute cada tool com os argumentos do roteiro A.
5. Abra a aba **Console** e confirme que os logs do servidor aparecem lá (stderr), sem corromper o
   protocolo.

Critérios de aprovação: os mesmos do roteiro A, agora pela UI.

## 5. Roteiro C — Cliente demo com Ollama real

Este é o teste que depende de um modelo com suporte a tool calling.

### 5.1 Subir o Ollama e baixar o modelo

Com Docker Compose:

```bash
docker compose up -d ollama
docker compose exec ollama ollama pull llama3.1:8b
```

Com Ollama instalado localmente:

```bash
ollama serve
ollama pull llama3.1:8b
```

Confirme que o modelo responde antes de testar o cliente:

```bash
ollama run llama3.1:8b "Responda apenas OK"
```

### 5.2 Executar o cliente

```bash
mvn clean package
java -jar cliente-demo/target/cliente-demo-all.jar
```

Perguntas e resultados esperados:

| Pergunta | Comportamento esperado |
|---|---|
| `Tem estoque do AUR-0001?` | Resposta cita 12 unidades e/ou R$ 49,90, vindos da tool. |
| `Qual o status do PED-2026-0004?` | Resposta cita `PAGO`, itens e total R$ 108,40. |
| `Qual o endereço do CEP 01310-100?` | Resposta cita Avenida Paulista, Bela Vista, São Paulo/SP. |
| `Tem estoque do AUR-0003?` | Resposta informa que não há unidades disponíveis. |
| `Tem estoque do AUR-9999?` | Resposta informa que o SKU não foi encontrado; não inventa produto. |
| `Consulta o CEP 00000000` | Resposta informa CEP não encontrado ou falha controlada. |

Critérios de aprovação:

- O cliente inicia o servidor como subprocesso e lista as três tools no stderr.
- As respostas usam dados das tools; o modelo não inventa estoque, pedido ou endereço.
- Erros de SKU/CEP aparecem como mensagem compreensível, sem stack trace.
- A pergunta única também funciona:

```bash
java -jar cliente-demo/target/cliente-demo-all.jar "Tem estoque do AUR-0003?"
```

### 5.3 Diagnóstico rápido

| Sintoma | Verificação |
|---|---|
| `Connection refused` | O Ollama está rodando em `OLLAMA_BASE_URL`? |
| `model not found` | O modelo foi baixado? Confira `ollama list`. |
| Resposta sem tool | O modelo suporta tool calling? Tente `llama3.1:8b`. |
| Timeout | Aumente `OLLAMA_TIMEOUT_SECONDS`. |
| Cliente não acha o JAR | Rode da raiz ou defina `MCP_SERVER_JAR` com caminho absoluto. |

## 6. Roteiro D — Claude Desktop

1. Compile o servidor: `mvn -pl servidor package`.
2. Edite o arquivo de configuração do Claude Desktop:
   - Windows: `%APPDATA%\Claude\claude_desktop_config.json`
   - macOS: `~/Library/Application Support/Claude/claude_desktop_config.json`
   - Linux: `~/.config/Claude/claude_desktop_config.json`
3. Use caminho absoluto do JAR:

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

4. Reinicie o Claude Desktop.
5. Abra o ícone de ferramentas e confirme as três tools.
6. Peça: “Consulte o estoque do AUR-0001 e o status do PED-2026-0004.”

Critérios de aprovação: o Claude lista as tools e responde com os dados retornados pelo servidor.
Se não conectar, confira o caminho absoluto e se `java` está no `PATH` do aplicativo.

## 7. Roteiro E — Claude Code e Docker

### Claude Code

```bash
claude mcp add loja-aurora -- java -jar /caminho/absoluto/mcp-server-java-langchain4j/servidor/target/servidor-all.jar
claude mcp list
```

Em uma sessão do Claude Code, peça uma consulta de estoque. Depois:

```bash
claude mcp remove loja-aurora
```

Critério de aprovação: a tool aparece em `claude mcp list` e é executada na conversa.

### Docker

```bash
docker build -t loja-aurora-mcp .
npx @modelcontextprotocol/inspector --cli docker run -i --rm loja-aurora-mcp --method tools/list
```

Critério de aprovação: a imagem inicia, responde ao handshake e lista as três tools. O container
precisa de `-i` para receber o protocolo por stdin.

## 8. Roteiro F — ViaCEP real e falha controlada

1. Com internet, execute `consultar_cep` com `01310-100` e confirme o endereço.
2. Execute com `99999-999` e confirme a mensagem de CEP não encontrado.
3. Execute com `123` e confirme a validação de formato, sem chamada HTTP.
4. Opcional: bloqueie a saída de rede ou aponte `VIACEP_BASE_URL` para uma porta fechada e confirme
   que a tool retorna uma falha controlada, sem derrubar o servidor.

Critérios de aprovação: erros não vazam stack trace ou corpo bruto; o servidor continua atendendo
outras tools depois da falha.

## 9. Registro de execução

Preencha uma linha por execução. Use “Pendente” até o teste ser realmente executado.

| Data | Ambiente | Teste | Resultado | Evidência |
|---|---|---|---|---|
| 2026-11-28 | Windows 10, Java 21, Inspector CLI | `tools/list` e as três tools | **Passou** | Saídas com 12 unidades, `PAGO` e Avenida Paulista. |
| 2026-11-28 | Windows 10, Docker 29 | Build da imagem e `tools/list` no container | **Passou** | Imagem `loja-aurora-mcp` respondeu às 3 tools. |
| 2026-11-28 | Windows 10, `mvn clean verify` | 24 unitários + 2 integrações | **Passou** | Build local com sucesso. |
| 2026-11-28 | Windows 10, ViaCEP real | `consultar_cep` com `01310-100` | **Passou** | Avenida Paulista, Bela Vista, São Paulo/SP. |
| — | — | Inspector web | **Pendente** | — |
| — | — | Cliente com Ollama real | **Pendente** | Bloqueado neste ambiente por falta de espaço em disco; o E2E com mock passou. |
| — | — | Claude Desktop | **Pendente** | — |
| — | — | Claude Code | **Pendente** | — |
| — | — | ViaCEP indisponível | **Pendente** | — |

## 10. Critério para encerrar a validação

A validação manual é considerada concluída quando:

- todos os roteiros obrigatórios estiverem marcados como **Passou**;
- o cliente demo responder usando as tools com um modelo real no Ollama;
- o servidor funcionar no Inspector web;
- Claude Desktop e Claude Code listarem e executarem as tools;
- a tabela da seção 9 estiver preenchida com data, ambiente e evidência.

Se algum roteiro falhar, registre o erro, o comando executado e o trecho relevante do stderr. Não
marque como “Passou” sem evidência.
