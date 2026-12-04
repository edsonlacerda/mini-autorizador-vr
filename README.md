# Mini Autorizador VR

API REST em Java 21 e Spring Boot para criar cartões com R$ 500,00, consultar o saldo e autorizar débitos. O serviço usa Spring JDBC e o MySQL 5.7 do Compose fornecido no desafio.

## Executar a partir de um clone limpo

Instale o JDK 21 e o Docker com Compose v2. A API usa a porta `8080` e o MySQL usa a porta `3306`. O projeto inclui o Gradle Wrapper para Linux e Windows.

```sh
git clone https://github.com/edsonlacerda/mini-autorizador-vr.git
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
| Gerar o JAR e executar os testes | `./gradlew clean build` | `.\gradlew.bat clean build` |

A aplicação cria a tabela `cartao` ao iniciar e preserva os registros nos próximos inícios. A conexão padrão usa `localhost:3306/miniautorizador`, usuário `root` e senha vazia, conforme o Compose. As variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` permitem escolher outra base de testes. O relatório da suíte fica em `build/reports/tests/test/index.html`.

## Contratos HTTP

| Requisição | Sucesso | Recusa |
|---|---|---|
| `POST /cartoes` com `numeroCartao` e `senha` | `201` com os dois campos recebidos em JSON | `422` com os dados da tentativa duplicada |
| `GET /cartoes/{numeroCartao}` | `200` com o número decimal diretamente no corpo, como `495.15` | `404` com corpo vazio |
| `POST /transacoes` com `numeroCartao`, `senhaCartao` e `valor` | `201` com o texto `OK` | `422` com o texto `CARTAO_INEXISTENTE`, `SENHA_INVALIDA` ou `SALDO_INSUFICIENTE` |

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
- **Autorização.** Dentro de um método `@Transactional`, a aplicação faz `SELECT ... FOR UPDATE` pela chave do cartão. Verifica existência, senha e saldo nessa ordem. Se o saldo cobre o valor, o `UPDATE` debita o cartão na mesma conexão e transação. Uma recusa encerra a transação sem alterar o saldo. A persistência contém o cartão e seu saldo atual.
- **Concorrência.** O InnoDB mantém o bloqueio da linha até o término da transação. Se duas instâncias tentam debitar os últimos R$ 10,00, a segunda aguarda a primeira e lê o saldo já atualizado. Por isso somente uma requisição pode gastar esses R$ 10,00.

## Cenários de aceite

`AceiteHttpTest` executa o roteiro da banca via HTTP. Cria um cartão, verifica `500.00`, debita `4.85`, verifica `495.15`, debita o restante e verifica `0.00`. Depois confirma as três recusas e consulta o saldo após cada tentativa.

O teste de concorrência inicia uma segunda JVM a partir do JAR. Cada processo tem seu servidor HTTP e seu pool de conexões para o mesmo MySQL. Duas requisições de `10.00` aguardam a mesma barreira de partida. O teste exige exatamente um `201 OK`, um `422 SALDO_INSUFICIENTE` e saldo `0.00` nas duas instâncias. O cenário roda três vezes, cada vez com um cartão novo. A suíte remove os cartões de teste ao final de cada caso.
