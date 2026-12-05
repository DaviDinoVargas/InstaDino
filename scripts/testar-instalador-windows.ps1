<#
.SYNOPSIS
  Testa de ponta a ponta o instalador MSI e o desinstalador personalizado em um Windows real.
.DESCRIPTION
  Cenários (cada um confere o resultado e falha com mensagem clara):
    1. instalar em silêncio; atalhos do menu Iniciar (programa e desinstalador); registro de programas; criar dados;
    2. desinstalador com o InstaDino aberto: recusa (código 3) e não altera nada;
    3. argumentos inválidos: código 2;
    4. "somente dados": o programa fica e os dados somem;
    5. "manter dados": o programa some e os dados ficam;
    6. "apagar dados": o programa e os dados somem;
    7. desinstalação padrão do Windows (msiexec /x): o programa some e os dados ficam.
  Usa o caminho padrão de dados do aplicativo (%LOCALAPPDATA%\InstaDinoDados): rode só em máquina de teste/CI.
#>
[CmdletBinding()]
param(
    [string]$Msi = (Get-ChildItem (Join-Path (Split-Path -Parent $PSScriptRoot) 'dist') -Filter 'InstaDino-*.msi' | Select-Object -First 1).FullName
)
$ErrorActionPreference = 'Stop'
# Na CI as anotações são a forma de ver o motivo da falha: toda falha vira uma anotação de erro antes de sair.
trap { Write-Host "::error title=Instalador::$($_.Exception.Message -replace '[\r\n%]', ' ') (linha $($_.InvocationInfo.ScriptLineNumber))"; exit 1 }
if (-not $Msi -or -not (Test-Path $Msi)) { throw 'MSI não encontrado (gere com scripts\empacotar-windows.ps1 -Tipo msi).' }
$raiz = Split-Path -Parent $PSScriptRoot
$programa = Join-Path $env:LOCALAPPDATA 'InstaDino'
$dados = Join-Path $env:LOCALAPPDATA 'InstaDinoDados'
$exe = Join-Path $programa 'InstaDino.exe'
$desinstalador = Join-Path $programa 'Desinstalar InstaDino.exe'
$menu = Join-Path $env:APPDATA 'Microsoft\Windows\Start Menu\Programs\InstaDino'
$resultado = Join-Path $env:TEMP 'instadino-desinstalacao.codigo'
$registro = Join-Path $env:TEMP 'instadino-desinstalador.log'

function Passo([string]$texto) { Write-Host ""; Write-Host "=== $texto"; Write-Host "::notice title=Instalador::$texto" }

function Instalar {
    $p = Start-Process msiexec.exe -ArgumentList '/i', "`"$Msi`"", '/qn', '/l*v', (Join-Path $env:TEMP 'instalacao.log') -Wait -PassThru
    if ($p.ExitCode -ne 0) { throw "Instalação falhou (msiexec código $($p.ExitCode))." }
    foreach ($arquivo in $exe, $desinstalador) {
        if (-not (Test-Path $arquivo)) { throw "Não encontrado após a instalação: $arquivo" }
    }
}

function CriarDados {
    & (Join-Path $PSScriptRoot 'testar-pacote-windows.ps1') -Executavel $exe -PastaDeDados $dados -Manter -Segundos 15
    if (-not (Test-Path (Join-Path $dados 'instadino.db'))) { throw 'Os dados não foram criados.' }
}

function DadosExistem { (Test-Path (Join-Path $dados 'instadino.db')) -or (Test-Path (Join-Path $dados 'chave-do-banco.protegida')) }

function RodarDesinstalador([string[]]$argumentos) {
    Remove-Item $resultado -ErrorAction SilentlyContinue
    $p = Start-Process -FilePath $desinstalador -ArgumentList $argumentos -Wait -PassThru
    return $p.ExitCode
}

function EsperarRemocaoDoPrograma {
    for ($i = 0; $i -lt 90; $i++) {
        if (-not (Test-Path $exe) -and (Test-Path $resultado)) { break }
        Start-Sleep -Seconds 2
    }
    if (Test-Path $exe) { throw 'O programa continua instalado depois de esperar a remoção.' }
    $codigo = ('' + (Get-Content $resultado -Raw)).Trim()
    if ($codigo -eq '') { throw 'O arquivo com o código de saída da remoção está vazio.' }
    if ($codigo -ne '0') { throw "A remoção terminou com código $codigo (veja o log do msiexec em %TEMP%)." }
}

function Esperar([bool]$condicao, [string]$mensagem) { if (-not $condicao) { throw $mensagem } }

Remove-Item $registro, $resultado -ErrorAction SilentlyContinue

Passo '1. Instalar, atalhos e registro'
Instalar
if (-not (Test-Path $menu)) { Get-ChildItem (Split-Path $menu) | ForEach-Object { Write-Host "  menu: $($_.Name)" }; throw "Pasta do menu Iniciar não encontrada: $menu" }
Get-ChildItem $menu | ForEach-Object { Write-Host "  atalho: $($_.Name)" }
foreach ($nome in 'InstaDino.lnk', 'Desinstalar InstaDino.lnk') {
    Esperar (Test-Path (Join-Path $menu $nome)) "Atalho ausente no menu Iniciar: $nome"
}
# O código do produto muda a cada versão, mas o UpgradeCode (--win-upgrade-uuid) é fixo: é por ele que se acha o produto.
$codigoDeAtualizacao = '{B7205170-DEF6-4BBA-B5EF-AFAF40836B5A}'
$windowsInstaller = New-Object -ComObject WindowsInstaller.Installer
$produtos = @($windowsInstaller.RelatedProducts($codigoDeAtualizacao))
Esperar ($produtos.Count -eq 1) "Esperava 1 produto instalado com o UpgradeCode $codigoDeAtualizacao; encontrou $($produtos.Count)."
$codigoDoProduto = $produtos[0]
$nome = $windowsInstaller.ProductInfo($codigoDoProduto, 'ProductName')
$tipo = $windowsInstaller.ProductInfo($codigoDoProduto, 'AssignmentType')  # 0 = por usuário, 1 = por computador
Write-Host "  produto: $codigoDoProduto nome '$nome' versão $($windowsInstaller.ProductInfo($codigoDoProduto, 'VersionString')) tipo $tipo"
Esperar ($nome -eq 'InstaDino') "Nome de produto inesperado: $nome"
# Onde o Windows registrou o programa em "Aplicativos e recursos" (diagnóstico: o desinstalador procura nestes lugares)
$achados = @()
foreach ($raizDoRegistro in 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall', 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall', 'HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall') {
    $chave = Join-Path $raizDoRegistro $codigoDoProduto
    if (Test-Path $chave) { $achados += "$chave (DisplayName=$((Get-ItemProperty $chave).DisplayName))" }
}
Write-Host "::notice title=Registro::$($achados -join ' | ')"
Esperar ($achados.Count -ge 1) "O programa não aparece em Aplicativos e recursos (nenhuma chave de desinstalação para $codigoDoProduto)."
CriarDados

Passo '2. Com o InstaDino aberto o desinstalador recusa e não altera nada'
$aberto = Start-Process $exe -PassThru
Start-Sleep -Seconds 12
$codigo = RodarDesinstalador @('--apagar-dados', '--silencioso')
Stop-Process -Id $aberto.Id -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 2
Esperar ($codigo -eq 3) "Esperava código 3 (aplicativo aberto), veio $codigo."
Esperar ((Test-Path $exe) -and (DadosExistem)) 'O desinstalador alterou algo mesmo com o aplicativo aberto.'
Write-Host '  OK: recusou e nada foi alterado.'

Passo '3. Argumentos inválidos'
$codigo = RodarDesinstalador @('--formatar-disco')
Esperar ($codigo -eq 2) "Esperava código 2 (uso inválido), veio $codigo."
$codigo = RodarDesinstalador @('--silencioso')
Esperar ($codigo -eq 2) "Esperava código 2 (silencioso sem ação), veio $codigo."
Esperar ((Test-Path $exe) -and (DadosExistem)) 'Argumentos inválidos alteraram algo.'
Write-Host '  OK.'

Passo '4. Somente dados: o programa fica, os dados somem'
$codigo = RodarDesinstalador @('--somente-dados', '--silencioso')
Esperar ($codigo -eq 0) "Esperava código 0, veio $codigo."
Esperar (Test-Path $exe) 'O programa foi removido, mas só os dados deviam sair.'
Esperar (-not (DadosExistem)) 'Os dados continuam depois de "somente dados".'
Esperar (-not (Test-Path $dados)) 'A pasta de dados vazia deveria ter sido removida.'
Write-Host '  OK.'

Passo '5. Manter dados: o programa some, os dados ficam'
CriarDados
$codigo = RodarDesinstalador @('--manter-dados', '--silencioso')
Esperar ($codigo -eq 0) "Esperava código 0, veio $codigo."
EsperarRemocaoDoPrograma
Esperar (DadosExistem) 'Os dados foram apagados por "manter dados".'
Esperar (-not (Test-Path $desinstalador)) 'O desinstalador ainda existe depois da remoção.'
Write-Host '  OK.'

Passo '6. Apagar dados: o programa e os dados somem'
Instalar
CriarDados
$codigo = RodarDesinstalador @('--apagar-dados', '--silencioso')
Esperar ($codigo -eq 0) "Esperava código 0, veio $codigo."
EsperarRemocaoDoPrograma
Esperar (-not (Test-Path $dados)) 'A pasta de dados continua depois de "apagar dados".'
Write-Host '  OK.'

Passo '7. Desinstalação padrão do Windows mantém os dados'
Instalar
CriarDados
$p = Start-Process msiexec.exe -ArgumentList '/x', "`"$Msi`"", '/qn', '/l*v', (Join-Path $env:TEMP 'desinstalacao-padrao.log') -Wait -PassThru
Esperar ($p.ExitCode -eq 0) "msiexec /x falhou (código $($p.ExitCode))."
Esperar (-not (Test-Path $exe)) 'O programa continua instalado.'
Esperar (DadosExistem) 'A desinstalação padrão apagou os dados do usuário.'
Write-Host '  OK.'
Remove-Item $dados -Recurse -Force -ErrorAction SilentlyContinue

Write-Host ''
Write-Host 'Instalador e desinstalador: todos os cenários passaram.'
if (Test-Path $registro) { Write-Host '--- registro do desinstalador:'; Get-Content $registro }
