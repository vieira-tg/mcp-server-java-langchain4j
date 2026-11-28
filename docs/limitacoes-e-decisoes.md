# Limitações e decisões técnicas

Este documento registra o que foi verificado antes de codificar, o que o módulo de servidor realmente
oferece na versão fixada e por que este projeto usa apenas um subconjunto.

## 1. Módulo usado no servidor

O módulo `langchain4j-mcp` do núcleo LangChain4j é um **cliente** MCP. Ele não cria servidor. Para o
lado servidor, este projeto usa o módulo comunitário:

```xml
<dependency>
    <groupId>dev.langchain4j</groupId>
    <artifactId>langchain4j-community-mcp-server</artifactId>
    <version>1.24.0-beta34</version>
</dependency>
```

Ele expõe métodos anotados com `@Tool` como tools MCP e oferece `StdioMcpServerTransport`, que fala
JSON-RPC em `System.in`/`System.out`.

### O que foi lido antes de implementar

- Página oficial de tutorial: <https://docs.langchain4j.dev/tutorials/mcp-stdio-server>
- Código-fonte do módulo na tag `1.24.0-beta34`:
  <https://github.com/langchain4j/langchain4j-community/tree/1.24.0-beta34/mcp/langchain4j-community-mcp-server>
- POM do módulo e BOMs do núcleo/comunidade no Maven Central.
- Código de `McpServer`, `StdioMcpServerTransport` e `JdkHttpMcpServerTransport`.

O diretório do módulo **não possui README próprio** na tag usada. A documentação oficial e o código
foram tratados como fonte de verdade; quando divergiram, o código da versão fixada prevaleceu.

## 2. Versões e compatibilidade

| Artefato | Versão | Origem |
|---|---|---|
| `dev.langchain4j:langchain4j` | `1.24.0` | BOM do núcleo |
| `dev.langchain4j:langchain4j-mcp` | `1.24.0-beta34` | BOM do núcleo (`langchain4j.beta.version`) |
| `dev.langchain4j:langchain4j-community-mcp-server` | `1.24.0-beta34` | BOM da comunidade |
| `dev.langchain4j:langchain4j-ollama` | `1.24.0` | BOM do núcleo |

Verificação feita em novembro de 2026:

- O núcleo estável mais recente era `1.24.1`, mas o módulo comunitário de servidor ainda estava em
  `1.24.0-beta34`.
- O BOM `langchain4j-bom:1.24.0` declara `langchain4j.beta.version=1.24.0-beta34`.
- O BOM `langchain4j-community-bom:1.24.0-beta34` publica o servidor MCP nessa versão.

Por isso o projeto fixa **núcleo 1.24.0**, e não 1.24.1. Misturar 1.24.1 com o servidor
`1.24.0-beta34` pode funcionar, mas não é o par publicado e testado. Atualize os três artefatos juntos
e rode `mvn verify` novamente.

## 3. Primitivas e transportes suportados

Na versão `1.24.0-beta34`, o `McpServer` implementa:

| Primitiva | Métodos JSON-RPC | Situação |
|---|---|---|
| Tools | `tools/list`, `tools/call` | Implementado e usado neste projeto. |
| Resources | `resources/list`, `resources/read` | Implementado no módulo; não exposto aqui. |
| Prompts | `prompts/list`, `prompts/get` | Implementado no módulo; não exposto aqui. |
| Sampling | — | Não implementado no servidor. |
| Elicitation | — | Não implementado no servidor. |
| Roots | — | Não implementado no servidor. |
| Logging | — | Não implementado no servidor. |
| Progress | — | Não implementado no servidor. |
| Completion | — | Não implementado no servidor. |

Transportes disponíveis no módulo:

- **stdio** (`StdioMcpServerTransport`): um cliente local por processo, sem rede. É o transporte deste
  projeto.
- **Streamable HTTP stateless** (`JdkHttpMcpServerTransport`): usa `com.sun.net.httpserver`, escuta em
  `127.0.0.1:8080/mcp` por padrão e é somente POST. Não é usado aqui.

> A página oficial de tutorial ainda afirma que o módulo não oferece HTTP. O código da tag
> `1.24.0-beta34` oferece `JdkHttpMcpServerTransport`. Como este projeto usa stdio, a divergência não
> afeta a execução, mas fica registrada para quem for reutilizar o módulo.

O servidor anuncia por padrão o protocolo MCP `2025-06-18` e negocia capacidades no `initialize`.
O cliente demo fixa `2025-11-25` (modo legado do `DefaultMcpClient`) para não gastar uma tentativa de
detecção do protocolo moderno `2026-07-28`, que o servidor comunitário não implementa.

## 4. Limitações que importam para produção

1. **Status beta e comunitário.** O módulo não é o SDK oficial de MCP. A API pode quebrar entre
   versões `-betaN`. Para produção, avalie o SDK Java oficial.
2. **Sem autenticação no transporte HTTP.** O `JdkHttpMcpServerTransport` não aplica autenticação ou
   TLS. Se for usado, coloque atrás de um proxy/security layer e restrinja origens.
3. **stdio é local e single-client.** O processo é iniciado pelo cliente; não há múltiplos clientes
   concorrentes nem acesso remoto.
4. **Sem primitivas de interação.** O servidor não pede input ao usuário (elicitation), não faz
   sampling no cliente e não envia logs/progresso MCP.
5. **Dados em memória.** O catálogo e os pedidos são carregados na subida. Alterações em JSON exigem
   reiniciar o servidor. Não há escrita.
6. **ViaCEP é dependência externa.** O demo usa a API pública; indisponibilidade ou rate limit
   afetam apenas `consultar_cep`. Em produção, considere cache, timeout menor e fallback.
7. **Schemas gerados por reflexão.** O cliente precisa enviar argumentos com os nomes declarados em
   `@P(name=...)`. O build ativa `-parameters`; sem isso, o schema usaria `arg0`, `arg1`.
8. **Modelo local.** O cliente depende de um modelo Ollama com suporte a tool calling. Modelos
   pequenos podem não chamar a tool corretamente; o padrão documentado é `llama3.1:8b`.

## 5. Alternativa se o módulo não atender

Se você precisa de MCP moderno (`2026-07-28`), HTTP com sessão, autenticação, sampling, elicitation,
roots, logging, progress ou completion no servidor, não force o módulo comunitário. Use uma destas
alternativas, sem trocar a biblioteca em silêncio:

- **SDK Java oficial de MCP** — <https://github.com/modelcontextprotocol/java-sdk>
- **Spring AI MCP Server** — <https://docs.spring.io/spring-ai/reference/api/mcp/mcp-server-boot-starter-docs.html>
- **Helidon MCP**, **Micronaut MCP**, **Quarkus MCP Server** ou **Tachyon**, conforme a stack.

Este repositório mantém o cliente LangChain4j (`langchain4j-mcp`) e o servidor comunitário apenas
porque o objetivo é demonstrar o ecossistema LangChain4j em um cenário local e somente leitura.

## 6. Por que não há serviço de servidor no docker-compose

O servidor usa stdio. Ele não é um serviço de rede: é um subprocesso cujo `stdin` e `stdout` são
propriedade do cliente. O `docker-compose.yml` sobe apenas o **Ollama**; o cliente roda no host,
inicia o JAR do servidor com `java -jar` e conversa por pipes. Colocar o servidor como serviço no
compose exigiria um adaptador HTTP, o que mudaria o transporte demonstrado.

Se quiser testar o servidor isolado em Docker, use:

```bash
docker build -t loja-aurora-mcp .
npx @modelcontextprotocol/inspector docker run -i --rm loja-aurora-mcp
```

## 7. Validação manual

Os testes que dependem de modelo real no Ollama, interface web do Inspector, Claude Desktop, Claude
Code e indisponibilidade da ViaCEP são **manuais** e não fazem parte do CI. O roteiro completo,
critérios de aprovação e tabela de registro estão em
[`docs/validacao-manual.md`](validacao-manual.md).

## 8. Segurança e dados não confiáveis

- Argumentos vindos do cliente são validados por formato e tamanho antes de qualquer uso.
- Resultados de tools são serializados como dados; nunca são interpretados como instrução.
- Mensagens de erro para o modelo não incluem stack trace, caminho local ou corpo bruto de terceiros.
- Não há segredo no repositório. `.env.example` documenta apenas valores públicos de desenvolvimento.
- O domínio, nomes, pedidos e CEPs de exemplo são fictícios; a consulta de CEP usa uma API pública.
