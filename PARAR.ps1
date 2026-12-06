$ErrorActionPreference = 'Stop'
$arquivo = Join-Path $PSScriptRoot '.execucao/processos.json'
if (-not (Test-Path -LiteralPath $arquivo)) { Write-Host 'Nenhuma execucao registrada.'; return }
$raiz = [IO.Path]::GetFullPath($PSScriptRoot) + [IO.Path]::DirectorySeparatorChar
foreach ($registro in (Get-Content -Raw -LiteralPath $arquivo | ConvertFrom-Json)) {
    $jar = [IO.Path]::GetFullPath([string]$registro.jar)
    if (-not $jar.StartsWith($raiz,[StringComparison]::OrdinalIgnoreCase)) { throw 'Registro de processo fora deste projeto; encerramento recusado.' }
    $processo = Get-Process -Id $registro.id -ErrorAction SilentlyContinue
    if (-not $processo) { continue }
    $comando = Get-CimInstance Win32_Process -Filter "ProcessId = $($registro.id)"
    if ($processo.StartTime.ToUniversalTime().Ticks.ToString() -ne $registro.inicio -or -not $comando.CommandLine.Contains($jar)) { throw 'O PID foi reutilizado ou pertence a outro programa; nao sera encerrado.' }
    Stop-Process -Id $registro.id
    Wait-Process -Id $registro.id -Timeout 15 -ErrorAction SilentlyContinue
}
Remove-Item -LiteralPath $arquivo
Write-Host 'Somente os seis processos registrados desta AV5 foram encerrados. Dados e logs preservados.'
