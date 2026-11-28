# CURRENT_TASK.md — quadro de trabalho

Atualize este arquivo ao concluir cada etapa. Marque `[x]` apenas quando a verificação indicada
tiver sido executada.

## Etapa 0 — Base documental e estrutura

- [x] Criar `AI_RULES.md`, `ARCHITECTURE.md`, `CONTEXT.md` e `CURRENT_TASK.md`.
- [x] Definir o par de versões LangChain4j 1.24.0 + comunidade 1.24.0-beta34.
- [x] Criar o POM pai multi-módulo com Java 21.
- [x] Criar `.env.example`, `.gitignore`, `.dockerignore` e `docs/`.

## Etapa 1 — Servidor MCP

- [x] Criar domínio em records e carga de `catalogo.json`/`pedidos.json`.
- [x] Implementar `consultar_estoque`, `buscar_pedido` e `consultar_cep`.
- [x] Implementar `ViaCepClient` com timeout e tratamento de erro.
- [x] Criar `main` explícita com `McpServer` e `StdioMcpServerTransport`.
- [x] Configurar logs em stderr e JAR executável com shade.
- [x] Testar tools diretamente e CEP com WireMock.
- [x] Rodar `mvn -pl servidor verify`.

## Etapa 2 — Cliente demo

- [x] Criar CLI com `DefaultMcpClient`, `StdioMcpTransport` e `McpToolProvider`.
- [x] Integrar `AiServices` com `OllamaChatModel`.
- [x] Documentar variáveis de ambiente e execução.
- [x] Rodar `mvn -pl cliente-demo verify` (com o servidor já empacotado no reactor).
- [x] Validar o caminho completo com um mock da API do Ollama (`ClienteDemoE2EIT`).
- [ ] Validar uma conversa real com Ollama local (`llama3.1:8b` ou modelo equivalente), conforme
      [`docs/validacao-manual.md`](docs/validacao-manual.md).

## Etapa 3 — Teste de integração stdio

- [x] Subir o JAR do servidor pelo cliente MCP.
- [x] Listar as três tools.
- [x] Chamar cada tool e validar os resultados.
- [x] Usar WireMock para o CEP no subprocesso.
- [x] Rodar `mvn clean verify`.

## Etapa 4 — Infra e entrega

- [x] Dockerfile multi-stage com JRE 21.
- [x] `docker-compose.yml` para Ollama (sem serviço de servidor stdio).
- [x] Workflow do GitHub Actions com build, testes e imagem Docker.
- [x] README completo com diagrama, Inspector, Claude Desktop, Claude Code, tabela comparativa e
      nota sobre o status beta.
- [x] `LICENSE` MIT, `.env.example` e links.
- [x] Validar no MCP Inspector (CLI oficial: `initialize`, `tools/list`, `tools/call`).
- [x] Validar o caminho do cliente com a API do Ollama simulada (E2E).
- [ ] Validar o cliente com um modelo real no Ollama local (manual).
- [x] CI verde após o push.

## Etapa 5 — Validação manual

Os roteiros completos, critérios de aprovação e template de registro estão em
[`docs/validacao-manual.md`](docs/validacao-manual.md).

- [x] Inspector CLI (`initialize`, `tools/list`, `tools/call`).
- [ ] Inspector web.
- [x] Docker build + `tools/list` no container.
- [ ] Cliente demo com modelo real no Ollama.
- [ ] Claude Desktop.
- [ ] Claude Code.
- [x] ViaCEP real (`consultar_cep` com `01310-100`).
- [ ] Cenário de indisponibilidade da ViaCEP.
- [ ] Preencher a tabela de registro da validação manual.

## Comandos de verificação

```bash
# Build e testes completos
mvn clean verify

# JAR do servidor
mvn -pl servidor package
java -jar servidor/target/servidor-all.jar

# Inspector (CLI)
npx @modelcontextprotocol/inspector --cli java -jar servidor/target/servidor-all.jar --method tools/list

# Inspector (UI)
npx @modelcontextprotocol/inspector java -jar servidor/target/servidor-all.jar

# Cliente demo (Ollama local)
mvn clean package
java -jar cliente-demo/target/cliente-demo-all.jar
```

Roteiro manual completo: [`docs/validacao-manual.md`](docs/validacao-manual.md).

## Última validação local

- `mvn clean verify`: **SUCCESS** (24 testes unitários no servidor + 2 testes de integração).
- MCP Inspector CLI:
  - `tools/list`: 3 tools com schema correto.
  - `consultar_estoque`: `AUR-0001`, 12 unidades, R$ 49,90.
  - `buscar_pedido`: `PED-2026-0004`, status `PAGO`, total R$ 108,40.
  - `consultar_cep`: ViaCEP real retornou Avenida Paulista, Bela Vista, São Paulo/SP.
- stdout do servidor: somente linhas JSON-RPC; logs em stderr.
- Cliente E2E com Ollama simulado: `ClienteDemoE2EIT` passou (2 chamadas `/api/chat`).
- Docker: `docker build -t loja-aurora-mcp .` concluído com sucesso; imagem respondeu a
  `tools/list` via Inspector.
- GitHub Actions: workflow `CI` #2 concluído com sucesso nos jobs **Build e testes** e
  **Imagem Docker** (commit `4b3b1cd`), após o workflow #1 também verde (commit `18b55c2`).

## Bloqueios e dúvidas

- Nenhum bloqueio técnico no código.
- O módulo de servidor é comunitário e beta; qualquer atualização de versão exige nova validação do
  par núcleo/comunidade e do protocolo.
- A validação com um modelo **real** no Ollama e com os clientes externos será feita
  **manualmente**, seguindo [`docs/validacao-manual.md`](docs/validacao-manual.md). O caminho
  determinístico já é coberto pelo `ClienteDemoE2EIT`, que simula a API do Ollama e executa a tool
  real no servidor stdio.
- Neste ambiente, o download da imagem `ollama/ollama` falhou porque o disco `C:` ficou sem espaço
  (`read-only file system`). Isso não afeta o código, o CI ou os testes automatizados; apenas a
  execução manual com modelo real fica para o ambiente com espaço suficiente.
- Para concluir a validação manual, rode `ollama pull llama3.1:8b`, inicie o cliente e preencha a
  tabela de registro em `docs/validacao-manual.md`.
