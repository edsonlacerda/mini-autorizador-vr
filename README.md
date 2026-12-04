# Mini Autorizador VR com Spring Data JDBC

API REST em Java 21 e Spring Boot para criar cartões com R$ 500,00, consultar o saldo e autorizar débitos. Esta branch usa Spring Data JDBC e bloqueio otimista com `@Version` no MySQL 5.7 do Compose do desafio. A implementação com `JdbcClient` e bloqueio pessimista está na [branch de referência](https://github.com/edsonlacerda/mini-autorizador-vr/tree/jdbc-client-bloqueio-pessimista).

## Executar a partir de um clone limpo

Instale o JDK 21 e o Docker com Compose v2. A API usa a porta `8080` e o MySQL usa a porta `3306`. O projeto inclui o Gradle Wrapper para Linux e Windows.

```sh
git clone --branch spring-data-jdbc-bloqueio-otimista https://github.com/edsonlacerda/mini-autorizador-vr.git
cd mini-autorizador-vr
docker compose -f docker/docker-compose.yml up -d mysql
```

Na primeira inicialização, aguarde o MySQL criar o banco. Execute o comando abaixo até ele retornar uma versão `5.7.x`.

```sh
docker compose -f docker/docker-compose.yml exec -T mysql mysql --protocol=tcp -h 127.0.0.1 -uroot -D miniautorizador -e "SELECT VERSION()"
```

Na raiz do projeto, use o comando correspondente ao seu terminal. `bootRun` inicia a API em `http://localhost:8080`. Mantenha esse terminal aberto durante as chamadas manuais. Para executar apenas os testes, basta deixar o MySQL ligado. A suíte inicia suas próprias instâncias HTTP em portas livres.

| Ação | Linux ou WSL | Windows PowerShell |
|---|---|---|
| Iniciar a API | `./gradlew bootRun` | `.\gradlew.bat bootRun` |
| Executar todos os testes | `./gradlew clean test` | `.\gradlew.bat clean test` |
| Repetir apenas os cenários de aceite | `./gradlew test --tests '*AceiteHttpTest' --rerun-tasks` | `.\gradlew.bat test --tests '*AceiteHttpTest' --rerun-tasks` |
| Repetir os conflitos de versão controlados | `./gradlew test --tests '*ConflitosDeVersaoHttpTest' --rerun-tasks` | `.\gradlew.bat test --tests '*ConflitosDeVersaoHttpTest' --rerun-tasks` |
| Gerar o JAR e executar os testes | `./gradlew clean build` | `.\gradlew.bat clean build` |

A conexão padrão usa `localhost:3306/miniautorizador`, usuário `root` e senha vazia, conforme o Compose. As variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` permitem escolher outra base de testes. O relatório da suíte fica em `build/reports/tests/test/index.html`.

Na inicialização, o Liquibase cria o esquema em uma base vazia ou migra a tabela `cartao` criada pela `main`. Os cartões existentes recebem `versao = 0` e conservam número, hash da senha e saldo. Se uma instância da `main` ainda gravar nessa base, o gatilho `cartao_versao_legado` incrementa a versão no débito. Assim, uma leitura anterior a essa gravação também será reconhecida como desatualizada pela branch otimista.

## Contratos HTTP

| Requisição | Sucesso | Recusa |
|---|---|---|
| `POST /cartoes` com `numeroCartao` e `senha` | `201` com os dois campos recebidos em JSON | `422` com os dados da tentativa duplicada |
| `GET /cartoes/{numeroCartao}` | `200` com o número decimal diretamente no corpo, como `495.15` | `404` com corpo vazio |
| `POST /transacoes` com `numeroCartao`, `senhaCartao` e `valor` | `201` com o texto `OK` | `422` com o texto `CARTAO_INEXISTENTE`, `SENHA_INVALIDA` ou `SALDO_INSUFICIENTE` |

Se outra transação alterar o cartão em cada uma das três tentativas de débito, `POST /transacoes` retorna `503` com corpo vazio. Nesse caso, nenhum débito daquela requisição é aplicado. As transações concorrentes já confirmadas conservam seus efeitos.

### Exemplo no Linux

```sh
api=http://localhost:8080
curl -i -X POST "$api/cartoes" -H 'Content-Type: application/json' -d '{"numeroCartao":"6549873025634501","senha":"1234"}'
curl -i "$api/cartoes/6549873025634501"
curl -i -X POST "$api/transacoes" -H 'Content-Type: application/json' -d '{"numeroCartao":"6549873025634501","senhaCartao":"1234","valor":4.85}'
curl -i "$api/cartoes/6549873025634501"
```

### Exemplo no Windows PowerShell

```powershell
$api = 'http://localhost:8080'
Invoke-RestMethod -Method Post -Uri "$api/cartoes" -ContentType 'application/json' -Body '{"numeroCartao":"6549873025634501","senha":"1234"}'
(Invoke-WebRequest -UseBasicParsing -Uri "$api/cartoes/6549873025634501").Content
Invoke-RestMethod -Method Post -Uri "$api/transacoes" -ContentType 'application/json' -Body '{"numeroCartao":"6549873025634501","senhaCartao":"1234","valor":4.85}'
(Invoke-WebRequest -UseBasicParsing -Uri "$api/cartoes/6549873025634501").Content
```

As duas versões executam o mesmo exemplo. Com um número novo, as consultas retornam `500.00` e `495.15`. Repetir o cadastro desse número retorna `422` e conserva a senha e o saldo existentes.

## Decisões de implementação

- **Identidade e senha.** O número é uma `String` de 1 a 64 algarismos e conserva os zeros à esquerda. A chave primária garante a unicidade, inclusive em cadastros simultâneos. A senha deve conter ao menos um caractere que não seja espaço em branco. O banco guarda o hash PBKDF2 com salt aleatório. O cadastro devolve a senha da própria requisição, como exige o contrato. A aplicação omite as credenciais da representação dos pedidos nos logs.
- **Valores monetários.** O MySQL mantém o saldo em `DECIMAL(15,2)` e o Java usa `BigDecimal`. Cada débito deve ter valor positivo com até 13 dígitos inteiros e duas casas decimais no máximo. Zero, negativos, precisão excedida, campos obrigatórios ausentes e JSON malformado retornam `400` com corpo vazio.
- **Autorização.** `findById` lê o cartão sem solicitar bloqueio de escrita. O serviço verifica existência, senha e saldo, nessa ordem. Se o saldo cobre o débito, ele chama `save` na mesma transação. O Spring Data JDBC inclui a versão lida na condição do `UPDATE` e grava o novo saldo e a próxima versão juntos. Uma recusa de negócio encerra a avaliação sem gravar.
- **Conflito de versão.** Se outro débito avançou a versão, o `UPDATE` afeta zero linhas e o Spring Data JDBC lança `OptimisticLockingFailureException`. O Spring Retry repete somente essa falha. Cada tentativa abre uma transação `REQUIRES_NEW`, relê o cartão e refaz as validações. O limite é de três tentativas no total, contando a inicial.

## Cenários de aceite

`AceiteHttpTest` executa o roteiro da banca via HTTP. Cria um cartão, verifica `500.00`, debita `4.85`, verifica `495.15`, debita o restante e verifica `0.00`. Depois confirma as três recusas e consulta o saldo após cada tentativa.

O teste inicia uma segunda JVM a partir do JAR. Cada processo tem seu servidor HTTP e seu pool de conexões para o mesmo MySQL. Duas requisições de R$ 10,00, uma para cada instância, aguardam a mesma barreira de partida. Cada cenário roda três vezes com cartões novos.

| Saldo disponível | Respostas esperadas | Saldo final nas duas instâncias |
|---|---|---|
| R$ 10,00 | Uma `201` com `OK` e uma `422` com `SALDO_INSUFICIENTE` | `0.00` |
| R$ 20,00 | Duas `201` com `OK` | `0.00` |

`VersaoCartaoTest` verifica que uma gravação com versão antiga é rejeitada, inclusive após um débito no formato usado pela `main`. `ConflitosDeVersaoHttpTest` usa outra conexão para confirmar um débito entre a leitura e a gravação da requisição HTTP. O teste verifica a aprovação sobre o saldo relido, a recusa por saldo insuficiente e a resposta `503` após esgotar as tentativas. A suíte remove os cartões de teste ao final de cada caso.
