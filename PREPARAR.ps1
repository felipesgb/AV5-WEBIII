$ErrorActionPreference = 'Stop'
$destino = Join-Path $PSScriptRoot '.env'
if (Test-Path -LiteralPath $destino) { Write-Host '.env existente preservado.'; return }
function SegredoAleatorio {
    $bytes = New-Object byte[] 32
    $gerador = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $gerador.GetBytes($bytes); return [Convert]::ToBase64String($bytes) } finally { $gerador.Dispose() }
}
$configuracao = "AUTOBOTS_ADMIN_USER=admin`nAUTOBOTS_ADMIN_PASSWORD=$(SegredoAleatorio)`nJWT_SECRET=$(SegredoAleatorio)`n"
[IO.File]::WriteAllText($destino, $configuracao, (New-Object Text.UTF8Encoding($false)))
Write-Host '.env criado com senha inicial e chave JWT aleatorias. Consulte o arquivo para fazer login; nao o compartilhe.'
