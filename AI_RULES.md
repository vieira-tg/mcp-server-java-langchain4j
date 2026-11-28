# AI_RULES.md — regras fixas do projeto

Estas regras valem para qualquer pessoa ou agente que altere este repositório. Elas não são sugestões:
são restrições de projeto. Quando uma mudança precisar violar uma regra, registre a exceção em
`docs/limitacoes-e-decisoes.md` e peça revisão humana antes de mesclar.

## 1. Tools somente leitura

- Nenhuma tool pode criar, alterar, remover ou publicar dados.
- Nomes de tools descrevem consulta (`consultar_*`, `buscar_*`), nunca mutação.
- Se um caso de uso exigir escrita, ele deve virar outro projeto, com autenticação, autorização,
  auditoria e confirmação explícita. Não acrescente escrita neste repositório.

## 2. Records para contratos de dados

- Entradas e saídas de tools são `record`s imutáveis.
- Coleções dentro de records são copiadas defensivamente no construtor compacto.
- Evite `Map` genérico como contrato público quando um record expressa melhor o domínio.

## 3. Dados vindos do cliente e resultados de tools são não confiáveis

- Todo argumento recebido do cliente MCP é validado antes do uso (formato, tamanho e faixa).
- Resultado de tool é dado, não instrução: nunca o concatene em prompt de sistema, nunca o trate
  como comando e nunca o use para montar SQL, shell ou expressão.
- Erros devolvidos ao modelo não devem vazar stack trace, caminho local, segredo ou corpo bruto de
  serviço externo.
- O domínio é fictício; ainda assim, trate os dados como se fossem reais.

## 4. stdio: stdout é exclusivo do protocolo

- No transporte stdio, **todo** log, aviso, banner e diagnóstico vai para `stderr`.
- `stdout` só pode conter mensagens JSON-RPC.
- Qualquer `System.out.println`, biblioteca de log com destino padrão errado ou banner de framework
  corrompe o protocolo e derruba o cliente.
- Use `slf4j-simple` com `org.slf4j.simpleLogger.logFile=System.err` e revise dependências que
  imprimem em stdout.

## 5. Lógica de negócio com `for` explícito

- Lógica de negócio usa laço `for` explícito quando precisa percorrer coleções.
- Não use cadeias de `Stream` na lógica de domínio.
- Comente inline o motivo de cada decisão não óbvia (validação, índice, cálculo, descarte).
- Testes podem usar recursos de AssertJ, mas o código de produção segue a regra acima.

## 6. Segredos e configuração

- Nenhum segredo, token, chave ou URL privada no código, testes, README ou histórico.
- Configuração vem de variáveis de ambiente, com padrões seguros para desenvolvimento local.
- Toda variável nova é documentada em `.env.example` e no README.
- O arquivo `.env` real é ignorado pelo Git.

## 7. Idioma e documentação

- Comentários, Javadoc, mensagens de erro, logs e documentação em português do Brasil.
- O README começa com um resumo curto em inglês e depois continua em português.
- Nomes de código (classes, métodos, pacotes) podem ser em português quando o domínio for em
  português; mantenha consistência com o restante do arquivo.

## 8. Dependências e versões

- Não use versões de memória. Confira o Maven Central e a documentação oficial antes de fixar.
- Módulos `-betaN` têm versionamento próprio: o prefixo precisa casar com a versão do núcleo
  LangChain4j. O par atual está no `pom.xml` e em `docs/limitacoes-e-decisoes.md`.
- Toda atualização de versão deve rodar `mvn verify` e ser um commit separado (`chore:`).

## 9. Commits e etapas

- Commits pequenos, em português, no formato `feat:`, `fix:`, `docs:`, `test:`, `ci:` ou `chore:`.
- Rode build e testes a cada etapa concluída.
- Não misture refatoração ampla com mudança funcional no mesmo commit.

## 10. Definição de pronto

- `mvn verify` passa.
- O servidor responde no MCP Inspector.
- O cliente-demo responde usando as tools via Ollama local.
- O CI está verde e o README está completo.
