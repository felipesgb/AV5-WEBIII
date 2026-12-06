# AV4-WEBIII — AutoBots

Continuação da AV3 com autenticação JWT e autorização para **ADMINISTRADOR, GERENTE, VENDEDOR e CLIENTE**, conforme a ATVIV. Mantém Java 17, Spring Boot 4.1.1, JPA, HATEOAS, H2 e os cadastros anteriores. Spring Security 7.1.1 valida os tokens e as permissões sobre cada registro.

## Executar no Windows

Requisitos: JDK 17, PowerShell e internet para o primeiro download das dependências. Não precisa instalar Maven, MySQL, Docker ou Postman.

1. Clone e entre na pasta que contém pom.xml e mvnw.cmd:

```powershell
git clone https://github.com/felipesgb/AV4-WEBIII.git
cd .\AV4-WEBIII\automanager
```

Se baixou o ZIP, extraia tudo e abra o terminal em automanager. Não execute dentro do ZIP.

2. Configure o JDK **neste terminal**. Cole o caminho real da instalação, sem acrescentar bin:

```powershell
$env:JAVA_HOME = (Read-Host 'Pasta do JDK 17, sem bin').Trim().Trim('"')
if (-not (Test-Path "$env:JAVA_HOME\bin\javac.exe")) { throw 'Informe uma instalacao completa do JDK 17' }
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
.\mvnw.cmd -version
```

As duas versões devem indicar Java 17. JAVA_HOME não deve apontar para Common Files/Oracle/Java/javapath, que contém atalhos. Reabra e configure novamente se mudar de terminal.

3. Execute a verificação completa:

```powershell
.\mvnw.cmd clean verify
```

Resultado esperado: **102 testes, 0 falhas, 0 erros, 0 ignorados; BUILD SUCCESS**. São 62 testes herdados e 40 casos de segurança, incluindo login, assinatura e expiração, acesso a registros próprios, perfis combinados, tentativas de escalada e revogação. Os testes usam bancos H2 em memória separados do banco normal.

4. **Somente no primeiro início**, escolha uma senha de administrador com pelo menos 12 caracteres:

```powershell
$senhaInicial = Read-Host 'Escolha a senha inicial do administrador (12 caracteres ou mais)' -AsSecureString
$env:AUTOBOTS_ADMIN_PASSWORD = (New-Object Net.NetworkCredential('', $senhaInicial)).Password
.\mvnw.cmd spring-boot:run
```

Aguarde **Started AutomanagerApplication** e a conclusão da inicialização. O primeiro administrador terá login **admin** e a senha escolhida. Não existe senha padrão ou endpoint público de cadastro de administradores. Se a senha não for fornecida em um banco sem administrador, o programa recusa a inicialização com uma mensagem explicativa.

Mantenha o terminal aberto. Para parar, pressione Ctrl+C. Depois, remova a senha do ambiente desse terminal com `Remove-Item Env:AUTOBOTS_ADMIN_PASSWORD`. Nos próximos inícios, basta executar `.\mvnw.cmd spring-boot:run`: os dados e o administrador já estarão persistidos.

5. Abra **outro PowerShell**, faça login e use o token:

```powershell
$base = 'http://localhost:8080'
$senhaLogin = Read-Host 'Senha do administrador' -AsSecureString
$corpoLogin = @{nomeUsuario='admin'; senha=(New-Object Net.NetworkCredential('', $senhaLogin)).Password} | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "$base/auth/login" -ContentType 'application/json' -Body $corpoLogin
$corpoLogin = $null
$headers = @{Authorization="Bearer $($login.token)"}
Invoke-RestMethod -Uri "$base/auth/me" -Headers $headers
Invoke-RestMethod -Uri "$base/" -Headers $headers | ConvertTo-Json -Depth 15
```

O token expira em **15 minutos**. Faça login novamente quando receber 401. Abrir a raiz diretamente no navegador, sem o token, retorna **401**, que é o comportamento esperado. A aplicação é uma API REST, sem interface gráfica.

## Demonstração completa e Postman

Com o servidor rodando, abra outro terminal na **pasta principal AV4-WEBIII**, um nível acima de automanager, e execute:

```powershell
.\DEMONSTRAR.ps1
```

Informe a senha do administrador quando solicitada. O roteiro autentica o administrador, cadastra empresa, cliente, vendedor, fornecedor, veículo, itens e venda; depois autentica o cliente e consulta a compra dele. O retorno final começa com **AV4: login do administrador**. Pode ser repetido: usa identificadores novos a cada execução. Para outra porta, use `-Base http://localhost:8081`; para outro login de administrador, `-NomeUsuario seu-login`.

Como alternativa, importe **AV4.postman_collection.json**. Preencha a variável senha com a senha que você escolheu, execute Login JWT e depois as demais requisições em ordem. A coleção guarda o token automaticamente e envia o cabeçalho Bearer. Não exporte a coleção preenchida com senhas ou tokens.

## Perfis e permissões

| Perfil | Usuários | Serviços e mercadorias | Vendas |
|---|---|---|---|
| ADMINISTRADOR | CRUD completo, inclusive criar e remover administradores | CRUD completo | CRUD completo |
| GERENTE | CRUD de gerente, vendedor e cliente; sem acesso ao cadastro ou às credenciais de administradores | CRUD completo | CRUD completo |
| VENDEDOR | CRUD de clientes; sem promover clientes ou alterar perfis superiores | Somente leitura | Criar em seu próprio nome e ler as suas vendas; sem editar ou excluir |
| CLIENTE | Somente leitura do próprio cadastro | Sem acesso | Somente leitura das compras em que é consumidor |

Todos podem consultar a própria identidade em GET /auth/me e ler o próprio registro em /usuarios/{id}. Listagens de usuários, vendas, e-mails e credenciais são filtradas pela identidade autenticada: mudar os filtros da URL não amplia a permissão. Perfis combinados somam as leituras permitidas; um gerente ou vendedor não pode cadastrar ou alterar um usuário com perfis superiores misturados aos permitidos.

E-mails e credenciais acompanham as permissões do usuário proprietário. Alterar o usuarioId de uma credencial também exige autorização sobre o novo proprietário. Clientes só leem seus próprios metadados e não alteram credenciais por esses CRUDs. Senhas e hashes nunca aparecem nas respostas.

Empresas, veículos e o CRUD legado da AV2 (/clientes, documentos, telefones e endereços, incluindo aliases singulares) são exclusivos de administradores. O cadastro autenticado da AV4 é /usuarios: /clientes mantém a entidade legada, sem vínculo de identidade suficiente para liberar o acesso a clientes autenticados. Esta decisão evita um caminho alternativo aos dados protegidos. Os vínculos de documentos, telefones e endereços usados em /usuarios são preparados pelo administrador.

Os valores FUNCIONARIO e FORNECEDOR continuam aceitos para preservar os vínculos da AV3, mas **não concedem autorização de login**. Para um funcionário acessar como vendedor, um administrador deve atribuir VENDEDOR. A validação de vendas reconhece os novos perfis de funcionário.

## Rotas e exemplos

| Método e rota | Uso |
|---|---|
| POST /auth/login | Única rota pública: nomeUsuario e senha |
| GET /auth/me | Identidade autenticada e perfis atuais |
| GET / | Entrada HATEOAS, com coleções permitidas |
| /usuarios, /servicos, /mercadorias, /vendas | GET e POST na coleção; GET, PUT, PATCH e DELETE no item, respeitando a tabela |
| /empresas, /veiculos | CRUD administrativo |
| /emails, /credenciais-senha, /credenciais-codigo | CRUD com autorização pelo proprietário |
| /clientes, /documentos, /telefones, /enderecos | CRUD legado administrativo |

Exemplo: um administrador cria um vendedor em POST /usuarios, com Authorization: Bearer TOKEN:

```json
{"nome":"Bia","perfis":["VENDEDOR"],"empresaId":1}
```

Depois cria a credencial em POST /credenciais-senha:

```json
{"nomeUsuario":"bia","senha":"SenhaEscolhidaPeloUsuario","usuarioId":2}
```

Substitua os IDs pelos retornados pela API e a senha por uma escolha própria. O vendedor faz login e cria uma venda informando seu próprio ID em funcionarioId. Informar outro funcionário retorna 403. GET /usuarios não expõe outros clientes para quem tem apenas o perfil CLIENTE.

Os campos, vínculos e diferenças entre PUT e PATCH da AV3 foram preservados. Consulte [o contrato histórico](README-AV3.md) para os corpos completos; **as requisições desse guia agora exigem o token e as permissões da AV4**. AV3.postman_collection.json é histórico; para a entrega atual use a coleção AV4.

## Banco, chave e configurações

Execute sempre a partir de automanager. O banco fica em data/automanager.mv.db, e a chave JWT é gerada com aleatoriedade criptográfica em data/jwt.key. A chave tem 256 bits e é reutilizada após reiniciar. Esses arquivos são ignorados pelo Git; não devem ser compartilhados. Preserve ambos ao fazer backup. Em Linux, a chave criada recebe permissão de leitura/escrita somente para seu proprietário; no Windows, proteja a pasta com as permissões do seu usuário.

| Variável opcional | Efeito |
|---|---|
| AUTOBOTS_ADMIN_USER | Login do primeiro administrador; padrão admin |
| AUTOBOTS_ADMIN_PASSWORD | Senha escolhida para criar o primeiro administrador, somente se ainda não existir um |
| JWT_SECRET | Chave Base64 com pelo menos 32 bytes aleatórios; quando definida, substitui a chave local |
| JWT_KEY_FILE | Local do arquivo de chave; padrão ./data/jwt.key |
| JWT_TTL_SECONDS | Validade do token, entre 30 e 86400 segundos; padrão 900 |

Mudanças de senha, credencial, perfil ou empresa invalidam tokens antigos. Desativar ou excluir uma credencial também bloqueia os tokens; reativá-la não restaura tokens anteriores. Não há refresh token ou sessão de navegador: obtenha um novo JWT pelo login. O token é assinado, não criptografado; não coloque informações sigilosas nele nem o compartilhe.

## JAR, Eclipse e Linux

Depois de verify, pare qualquer servidor anterior e execute, a partir de automanager:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar .\target\automanager-0.0.1-SNAPSHOT.jar
```

No primeiro início, configure antes a senha inicial, como acima. Para outra porta, acrescente --server.port=8081. Não use duas execuções no mesmo arquivo de banco.

No Eclipse, importe automanager como Existing Maven Project, selecione JDK 17, configure AUTOBOTS_ADMIN_PASSWORD na configuração de execução inicial e use automanager como pasta de trabalho. Execute AutomanagerApplication.

No Linux, instale JDK 17 e, dentro de automanager, execute:

```sh
java -version
sh mvnw clean verify
read -r -s -p 'Senha inicial do administrador: ' AUTOBOTS_ADMIN_PASSWORD; echo
export AUTOBOTS_ADMIN_PASSWORD
sh mvnw spring-boot:run
```

O comando read acima é para Bash. Nos inícios posteriores, não precisa definir a senha novamente. Após encerrar, use unset AUTOBOTS_ADMIN_PASSWORD. Exemplos HTTP e a coleção Postman funcionam em qualquer sistema.

## Erros comuns

| Situação | Solução |
|---|---|
| JAVA_HOME inválido ou versão errada | Aponte para a pasta real do JDK 17 e confira mvnw -version no mesmo terminal. |
| Wrapper ou pom não encontrado | Entre em automanager e extraia também a pasta oculta .mvn. |
| Primeiro início recusado | Defina AUTOBOTS_ADMIN_PASSWORD com pelo menos 12 caracteres antes de iniciar. |
| 401 | Faça login; confira o cabeçalho Bearer, a expiração e se a credencial foi alterada/desativada. |
| 403 | A identidade é válida, mas o perfil ou o registro solicitado não permite a operação. |
| 400 | Confira campos, perfis, IDs, JSON e vínculos da venda. |
| 409 | Há duplicidade, vínculos impeditivos ou alteração concorrente. |
| Porta 8080 ocupada | Pare a outra execução ou acrescente --server.port=8081; ajuste as URLs. |
| Banco bloqueado | Pare outras instâncias que usam o mesmo data; mudar só a porta não libera o banco. |
| Chave inválida | JWT_SECRET precisa ser Base64 com pelo menos 32 bytes, ou preserve o arquivo gerado corretamente. |

Os testes não alteram seu banco normal. Os relatórios de falhas ficam em automanager/target/surefire-reports. Não use skipTests para validar a atividade. Para exposição fora do computador de avaliação, configure HTTPS, proteção contra tentativas repetidas e gestão de segredos. Não há recuperação de senha ou bloqueio automático de tentativas nesta atividade.

Veja [a implementação e a matriz de autorização](docs/ATVIV.md) e [as evidências de validação](docs/VALIDACAO-AV4.md). O repositório contém somente o commit novo desta AV, sem carregar os commits antigos.
