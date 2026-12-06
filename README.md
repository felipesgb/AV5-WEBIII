# AV5-WEBIII - AutoBots

Continuação da AV4: **cinco microsserviços REST independentes** consultam o AutoManager por HTTP, com autenticação e autorização JWT. Cada API tem projeto Maven, aplicação Spring Boot, JAR, porta e container próprios. A biblioteca `api-comum` compartilha somente código de segurança, cliente HTTP e paginação; não é um sexto serviço de consulta.

Mantém Java 17, Spring Boot 4.1.1, os cadastros, HATEOAS, H2 e as regras da AV4. O histórico Git desta AV começa do zero.

## Serviços e consultas

| Aplicação | Porta | Endpoint |
|---|---|---|
| AutoManager | 8080 | Cadastros e `POST /auth/login` |
| clientes-api | 8081 | `GET /empresas/{id}/clientes` |
| funcionarios-api | 8082 | `GET /empresas/{id}/funcionarios` |
| catalogo-api | 8083 | `GET /empresas/{id}/catalogo` |
| vendas-api | 8084 | `GET /empresas/{id}/vendas?inicio=2026-01-01&fim=2026-01-31` |
| veiculos-api | 8085 | `GET /empresas/{id}/veiculos` |

Todas as consultas exigem `Authorization: Bearer TOKEN`. Somente `/health` é público nas APIs de consulta; não contém dados de negócio. Login é feito apenas no AutoManager. A aplicação é uma API, sem interface gráfica na raiz.

## Executar no Windows com JDK 17

1. Clone e abra a **pasta principal**, onde está este README:

```powershell
git clone https://github.com/felipesgb/AV5-WEBIII.git
cd AV5-WEBIII
```

Se recebeu o ZIP, extraia tudo, incluindo `.mvn`, e abra o PowerShell na pasta que contém o `pom.xml` principal. Não execute dentro do ZIP nem entre em `automanager` para compilar esta entrega completa.

2. Configure o JDK real neste terminal, sem acrescentar `bin`:

```powershell
$env:JAVA_HOME = (Read-Host 'Pasta real do JDK 17, sem bin').Trim().Trim('"')
if (-not (Test-Path "$env:JAVA_HOME\bin\javac.exe")) { throw 'Informe uma instalacao completa do JDK 17' }
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
.\mvnw.cmd -version
```

Ambos devem indicar Java 17. Não use `Common Files/Oracle/Java/javapath`: essa pasta contém atalhos. O inicializador usa diretamente `JAVA_HOME/bin/java.exe` para conseguir acompanhar e encerrar os processos reais.

3. Compile e teste todos os módulos:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean verify
```

Resultado esperado: **157 testes, nenhuma falha ou erro; BUILD SUCCESS**. Inclui os 102 testes herdados, os relatórios da AV5, a comunicação HTTP, JWT, revogação, autorização, falhas na origem e os cinco módulos. Não use `skipTests` para validar a entrega.

4. Gere a configuração local e inicie:

```powershell
.\PREPARAR.ps1
.\INICIAR.ps1
```

`PREPARAR` cria `.env` com senha inicial de administrador e chave JWT aleatórias; preserva um arquivo existente. Consulte `.env` para ver sua senha, sem compartilhá-lo. Não há senha fixa no repositório. O banco inicial cria o login `admin` com a senha desse arquivo. Se já houver administrador no banco, sua senha permanece a original.

`INICIAR` abre os seis processos em segundo plano e aguarda os health checks. As portas 8080 a 8085 precisam estar livres. Não execute simultaneamente a versão nativa e a versão Docker. Os registros e logs locais ficam em `.execucao`; os dados H2 da execução nativa ficam em `data/` na raiz.

5. Demonstre as cinco APIs:

```powershell
.\DEMONSTRAR.ps1
```

O roteiro lê as credenciais locais de `.env`, faz login, cria uma empresa demonstrativa com cliente, funcionário, veículo, serviço, mercadoria e venda e consulta os cinco microsserviços. Mostra os totais e o JSON completo. Pode ser repetido: cada execução cria novos exemplos. Para apenas consultar uma empresa existente:

```powershell
.\DEMONSTRAR.ps1 -EmpresaId 2
```

Substitua `2` pelo ID desejado. O resultado final começa com **AV5: cinco consultas autenticadas concluidas**. Os exemplos são fictícios e permanecem no seu banco local.

6. Encerre somente esta execução:

```powershell
.\PARAR.ps1
```

O script confere o caminho do JAR e o início de cada processo antes de encerrar os PIDs registrados. Preserva dados e logs. Não encerra outras aplicações Java.

## Executar com Docker no Windows ou Ubuntu

Requisitos: Docker Desktop em modo containers Linux no Windows, ou Docker Engine com Compose v2 no Ubuntu. Não é necessário instalar JDK ou Maven no host para esta opção. Reserve memória suficiente para as seis JVMs; 4 CPUs e 4 GB disponíveis para esta stack são recomendados.

Na raiz, no PowerShell:

```powershell
.\PREPARAR.ps1
docker info
docker compose up -d --build --wait --wait-timeout 300
docker compose ps
```

No Ubuntu, gere a configuração com `bash PREPARAR.sh`, depois execute os mesmos comandos Docker. A primeira construção baixa imagens e dependências e pode demorar. São **seis containers**, todos com estado `healthy` ao concluir. As portas ficam publicadas somente em `127.0.0.1`.

Abra [health do AutoManager](http://127.0.0.1:8080/health) e [health de clientes](http://127.0.0.1:8081/health): devem retornar `status: ok`. No Windows, o mesmo `DEMONSTRAR.ps1` funciona com os containers. Como alternativa multiplataforma, use a coleção Postman ou os scripts Python abaixo.

```sh
docker compose logs -f
docker compose stop
docker compose up -d --wait --wait-timeout 300
```

`Ctrl+C` encerra apenas a visualização dos logs. `stop` e `down` preservam o volume `autobots-av5_automanager-data`. Não acrescente `-v` se quiser manter os dados. Alterar a senha em `.env` não muda a senha de um administrador já persistido. A execução nativa e o Docker usam bancos separados.

## Login manual e Postman

Importe **AV5.postman_collection.json**, preencha a variável `senha` com a senha inicial escolhida/gerada, execute Login JWT e ajuste `empresaId`. A coleção armazena o token automaticamente. As coleções AV3 e AV4 são históricas. Não exporte coleções preenchidas com senhas ou tokens.

No PowerShell, também é possível fazer login sem imprimir a senha:

```powershell
$senha = Read-Host 'Senha do administrador' -AsSecureString
$corpo = @{nomeUsuario='admin';senha=(New-Object Net.NetworkCredential('', $senha)).Password} | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/auth/login' -ContentType 'application/json' -Body $corpo
$corpo = $null
$headers = @{Authorization="Bearer $($login.token)"}
Invoke-RestMethod -Uri 'http://127.0.0.1:8081/empresas/1/clientes' -Headers $headers | ConvertTo-Json -Depth 20
```

Substitua o ID e o login conforme seus cadastros. Tokens expiram em 15 minutos; faça novo login ao receber 401. Abrir uma consulta diretamente no navegador, sem o cabeçalho Bearer, retorna 401.

## Contrato das respostas

As respostas incluem a empresa, `consultadoEm` em UTC, `pagina`, `tamanho`, `total`, `totalPaginas`, `_embedded` e links HATEOAS `self`, `inicio`, `next` e `prev` quando aplicáveis. Paginação começa em zero; tamanho padrão 50, máximo 100. Percorra `next` para obter todos os registros. Uma loja sem registros retorna coleção vazia com total zero; loja inexistente retorna 404.

- **Clientes e funcionários:** nome, nome social, perfis, empresa, documentos, telefones, endereço e e-mails. Clientes são usuários com perfil CLIENTE, vinculados a uma empresa; não se misturam aos clientes legados da AV2, que não têm vínculo com loja. Funcionários incluem ADMINISTRADOR, GERENTE, VENDEDOR e FUNCIONARIO legado, sem duplicação de perfis. Credenciais e hashes nunca são exportados.
- **Catálogo:** coleção única com `tipo: SERVICO` ou `MERCADORIA`, nome, descrição, valor e cadastro. Mercadorias incluem fabricação, validade, estoque e fornecedor. Somente mercadorias com estoque positivo e validade vigente aparecem como disponíveis. Serviços antigos que não tinham data registrada mantêm `cadastro: null`; não se inventa uma data histórica.
- **Vendas:** `inicio` e `fim` são obrigatórios em `yyyy-MM-dd`; os dois dias são inclusivos, usando a data de cadastro da venda. Cada venda contém seus serviços e mercadorias completos e os IDs dos participantes/veículo. A AV4 não armazenava preços históricos nem quantidades por item vendido: os valores vêm do catálogo atual e essa referência é identificada na resposta. Não são apresentados totais históricos fictícios.
- **Veículos atendidos:** veículos com pelo menos uma venda/atendimento registrado para a loja, com placa, modelo, tipo, proprietário e os atendimentos correspondentes. Um veículo somente cadastrado, sem atendimento, não entra no relatório. Um mesmo veículo não é repetido por ter várias vendas.

Os cinco relatórios são de leitura. Cadastros e alterações continuam no AutoManager. Uma nova consulta reflete o estado confirmado na origem, sem cache de relatórios.

## Autorização e falhas

**ADMINISTRADOR** pode consultar todas as lojas e a visão integral. **GERENTE** consulta somente a própria empresa e, nas exportações de pessoas, somente usuários gerenciáveis pelas regras da AV4; administradores e perfis superiores/misturados não são expostos por um caminho alternativo. **VENDEDOR e CLIENTE** não podem acessar essas exportações completas. Os CRUDs e acessos individuais da AV4 mantêm suas permissões anteriores.

Cada API valida localmente assinatura HS256, emissor, público e validade do JWT e confirma a identidade atual no AutoManager. O mesmo token é encaminhado à origem, que aplica novamente as permissões por empresa. Alterar/desativar uma credencial ou mudar perfil/empresa invalida o token nos cinco serviços. Nenhuma API lê o arquivo H2 ou usa credenciais administrativas ocultas para atender outra identidade.

| Código | Significado |
|---|---|
| 400 | ID, paginação, filtro ou período inválido |
| 401 | JWT ausente, inválido, expirado ou revogado |
| 403 | Perfil ou empresa não autorizados |
| 404 | Empresa/recurso inexistente |
| 405 | Escrita não oferecida pela API de consulta |
| 502 | Resposta inesperada/inválida do AutoManager |
| 503 | Origem indisponível, inclusive para validar a identidade |

Uma falha na origem não vira lista vazia nem libera o acesso. Consultas e erros sensíveis usam `Cache-Control: no-store`. `/health` informa somente disponibilidade. O segredo HMAC compartilhado permite compatibilidade com a AV4 e fica em `.env`, ignorado pelo Git; preserve-o junto ao banco para manter tokens após reiniciar. Para exposição pública, use HTTPS e gestão de segredos.

## Testes de integração e recuperação

Python 3.10+ é opcional para estes ensaios; não é necessário para executar as aplicações. Com a stack saudável:

```sh
python scripts/verificar-integracao.py
```

O teste cria exemplos em duas empresas e verifica **75 respostas HTTP reais**: dados completos, perfis, separação por loja, limites de datas, paginação, atualização imediata e revogação nos cinco serviços. Pode ser repetido e não imprime senhas ou tokens.

Somente com Docker, execute separadamente:

```sh
python scripts/verificar-recuperacao.py
```

Esse teste para e reinicia apenas o AutoManager desta stack, verifica 503 nas cinco APIs enquanto a origem está parada, preservação dos dados e do JWT e reinício independente de clientes-api. Não execute outros testes/demonstrações simultaneamente. Ele não remove volumes.

O workflow do GitHub verifica a compilação/testes em Windows e Ubuntu 24.04, os seis processos nativos no Windows e os containers em Linux. Consulte [requisitos implementados](docs/ATVV.md), [arquitetura](docs/ARQUITETURA-AV5.md) e [validação](docs/VALIDACAO-AV5.md). [README da AV4](README-AV4.md) e `DEMONSTRAR-AV4.ps1` preservam a referência anterior.

## Problemas comuns

| Situação | Solução |
|---|---|
| JAVA_HOME incorreto | Aponte para o JDK 17 real, sem `bin` e sem `javapath` |
| Wrapper não encontra configuração | Extraia `.mvn` e execute na raiz desta AV5 |
| Porta ocupada | Use `PARAR.ps1` para esta execução ou pare o container conhecido; não rode nativo e Docker juntos |
| Docker não responde | Abra Docker Desktop, selecione containers Linux e aguarde `docker info` |
| Primeiro início recusado | Execute PREPARAR e preserve `.env`; não publique seus valores |
| API unhealthy/503 | Confira os logs e `/health` do AutoManager; as consultas dependem dele |
| Banco bloqueado | Há outro processo usando o mesmo diretório `data`; encerre-o antes |
| 401 após mudar chave/credencial | Faça login novamente e use a mesma chave JWT nas seis aplicações |
| Cliente cadastrado não aparece | Use `/usuarios` com perfil CLIENTE e empresa; `/clientes` é o legado sem vínculo de loja |
| Veículo não aparece | Cadastre uma venda/atendimento vinculada ao veículo e à empresa |
