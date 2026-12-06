param([string]$NomeUsuario = 'admin', [Security.SecureString]$Senha, [long]$EmpresaId)
$ErrorActionPreference='Stop'
$config=@{}
if(Test-Path -LiteralPath (Join-Path $PSScriptRoot '.env')) { foreach($linha in Get-Content -LiteralPath (Join-Path $PSScriptRoot '.env')) { if($linha -match '^(AUTOBOTS_ADMIN_USER|AUTOBOTS_ADMIN_PASSWORD)=(.*)$'){$config[$Matches[1]]=$Matches[2]} } }
if(-not $Senha -and $config.ContainsKey('AUTOBOTS_ADMIN_PASSWORD')){$senhaTexto=$config['AUTOBOTS_ADMIN_PASSWORD'];$NomeUsuario=$config['AUTOBOTS_ADMIN_USER']}
else {if(-not $Senha){$Senha=Read-Host 'Senha do administrador' -AsSecureString};$senhaTexto=(New-Object Net.NetworkCredential('', $Senha)).Password}
$login=Invoke-RestMethod -Uri 'http://127.0.0.1:8080/auth/login' -Method Post -ContentType 'application/json' -Body (@{nomeUsuario=$NomeUsuario;senha=$senhaTexto}|ConvertTo-Json)
$senhaTexto=$null;$cabecalhos=@{Authorization="Bearer $($login.token)"}
if(-not $EmpresaId){
    function CriarExemplo($recurso,$dados){Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:8080/$recurso" -Headers $cabecalhos -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes(($dados|ConvertTo-Json -Depth 10)))}
    $sufixo=[Guid]::NewGuid().ToString('N').Substring(0,12)
    $empresa=CriarExemplo 'empresas' @{razaoSocial="Oficina AV5 $sufixo"};$EmpresaId=$empresa.id
    $cliente=CriarExemplo 'usuarios' @{nome='Cliente demonstrativo';perfis=@('CLIENTE');empresaId=$EmpresaId}
    $funcionario=CriarExemplo 'usuarios' @{nome='Vendedor demonstrativo';perfis=@('VENDEDOR');empresaId=$EmpresaId}
    $placa=(-join(1..3|ForEach-Object{[char](Get-Random -Minimum 65 -Maximum 91)}))+(Get-Random -Minimum 1000 -Maximum 10000)
    $veiculo=CriarExemplo 'veiculos' @{tipo='HATCH';modelo='Corolla';placa=$placa;proprietarioId=$cliente.id}
    $servico=CriarExemplo 'servicos' @{nome='Revisao';descricao='Revisao demonstrativa';valor=120.5;empresaId=$EmpresaId}
    $mercadoria=CriarExemplo 'mercadorias' @{nome='Filtro';valor=30.5;quantidade=10;fabricacao='2020-01-01';validade=[DateTime]::UtcNow.AddYears(5).ToString('yyyy-MM-dd');empresaId=$EmpresaId}
    $venda=CriarExemplo 'vendas' @{identificacao="AV5-$sufixo";empresaId=$EmpresaId;clienteId=$cliente.id;funcionarioId=$funcionario.id;veiculoId=$veiculo.id;servicosIds=@($servico.id);mercadoriasIds=@($mercadoria.id)}
    Write-Host "Exemplos criados na empresa $EmpresaId. Reexecute com -EmpresaId $EmpresaId para apenas consultar."
}
$recursos=@('clientes','funcionarios','catalogo','vendas','veiculos')
for($indice=0;$indice -lt $recursos.Count;$indice++){
    $recurso=$recursos[$indice];$porta=8081+$indice;$periodo=if($recurso -eq 'vendas'){'?inicio=2000-01-01&fim=2100-12-31'}else{''}
    $resposta=Invoke-RestMethod -Uri "http://127.0.0.1:$porta/empresas/$EmpresaId/$recurso$periodo" -Headers $cabecalhos
    Write-Host "$recurso-api: $($resposta.total) registros para a empresa $EmpresaId"
    $resposta|ConvertTo-Json -Depth 20
}
Write-Host 'AV5: cinco consultas autenticadas concluidas. Para testar isolamento, alteracoes e revogacao, execute scripts/verificar-integracao.py.'
