param([string]$NomeUsuario='admin',[Security.SecureString]$Senha,[long]$EmpresaId)
& (Join-Path $PSScriptRoot 'DEMONSTRAR-AV5.ps1') @PSBoundParameters
