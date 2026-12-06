$ErrorActionPreference = 'Stop'
$raiz = $PSScriptRoot
$execucao = Join-Path $raiz '.execucao'
$registroArquivo = Join-Path $execucao 'processos.json'
if (Test-Path -LiteralPath $registroArquivo) { throw 'Existe um registro de execucao. Use PARAR.ps1 antes de iniciar novamente.' }
if (-not (Test-Path -LiteralPath (Join-Path $raiz '.env'))) { & (Join-Path $raiz 'PREPARAR.ps1') }
if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/javac.exe'))) { throw 'Configure JAVA_HOME para a pasta real do JDK 17, sem bin e sem usar javapath.' }
$java = Join-Path $env:JAVA_HOME 'bin/java.exe'
$modulos = @('automanager','clientes-api','funcionarios-api','catalogo-api','vendas-api','veiculos-api')
foreach ($modulo in $modulos) {
    $versao = if ($modulo -eq 'automanager') { '0.0.1-SNAPSHOT' } else { '1.0.0' }
    if (-not (Test-Path -LiteralPath (Join-Path $raiz "$modulo/target/$modulo-$versao.jar"))) { throw 'Compile primeiro na raiz com .\mvnw.cmd clean verify' }
}
foreach ($porta in 8080..8085) {
    $tcp = New-Object Net.Sockets.TcpClient
    try { $tentativa = $tcp.BeginConnect('127.0.0.1',$porta,$null,$null); if ($tentativa.AsyncWaitHandle.WaitOne(200) -and $tcp.Connected) { throw "Porta $porta ocupada. Pare a outra execucao conhecida antes de iniciar." } } finally { $tcp.Dispose() }
}
New-Item -ItemType Directory -Path $execucao -Force | Out-Null
$anteriores = @{}
$processos = @()
try {
    foreach ($linha in [IO.File]::ReadAllLines((Join-Path $raiz '.env'))) {
        if ($linha -match '^(AUTOBOTS_ADMIN_USER|AUTOBOTS_ADMIN_PASSWORD|JWT_SECRET)=(.*)$') {
            $nome = $Matches[1]; $anteriores[$nome] = [Environment]::GetEnvironmentVariable($nome,'Process')
            [Environment]::SetEnvironmentVariable($nome,$Matches[2],'Process')
        }
    }
    for ($indice=0; $indice -lt $modulos.Count; $indice++) {
        $modulo = $modulos[$indice]; $porta=8080+$indice
        $versao = if ($modulo -eq 'automanager') { '0.0.1-SNAPSHOT' } else { '1.0.0' }
        $jar = Join-Path $raiz "$modulo/target/$modulo-$versao.jar"
        $argumentos = @('-Xmx256m','-jar',('"'+$jar+'"'),"--server.port=$porta",'--autobots.origem=http://127.0.0.1:8080')
        $processo = Start-Process -FilePath $java -ArgumentList $argumentos -WorkingDirectory $raiz -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $execucao "$modulo.out.log") -RedirectStandardError (Join-Path $execucao "$modulo.err.log")
        $processos += @{id=$processo.Id;inicio=$processo.StartTime.ToUniversalTime().Ticks.ToString();jar=$jar;modulo=$modulo}
    }
    [IO.File]::WriteAllText($registroArquivo,($processos | ConvertTo-Json -Depth 4),(New-Object Text.UTF8Encoding($false)))
    $limite = [DateTime]::UtcNow.AddSeconds(120)
    do {
        $saudaveis = 0
        foreach ($porta in 8080..8085) { try { $h = Invoke-RestMethod -Uri "http://127.0.0.1:$porta/health" -TimeoutSec 2; if ($h.status -eq 'ok') { $saudaveis++ } } catch {} }
        if ($saudaveis -eq 6) { Write-Host 'AV5 iniciada: AutoManager em 8080 e cinco APIs em 8081 a 8085. Use PARAR.ps1 para encerrar.'; return }
        Start-Sleep -Seconds 1
    } while ([DateTime]::UtcNow -lt $limite)
    throw 'A inicializacao nao terminou. Consulte os logs em .execucao e use PARAR.ps1.'
} finally {
    foreach ($nome in $anteriores.Keys) { [Environment]::SetEnvironmentVariable($nome,$anteriores[$nome],'Process') }
}
