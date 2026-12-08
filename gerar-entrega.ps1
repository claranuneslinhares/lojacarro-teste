param(
    [Parameter(Mandatory = $true)]
    [string]$Usuarios
)

$ErrorActionPreference = "Stop"
$Raiz = $PSScriptRoot
$Usuarios = (Resolve-Path -LiteralPath $Usuarios).Path
$Maven = Join-Path $Raiz "mvnw.cmd"

foreach ($Pasta in @(
    $Usuarios,
    (Join-Path $Raiz "Log"),
    (Join-Path $Raiz "TestDrive")
)) {
    if (!(Test-Path -LiteralPath (Join-Path $Pasta "pom.xml"))) {
        throw "pom.xml nao encontrado em: $Pasta"
    }
}

function Compilar([string]$Pasta) {
    Push-Location -LiteralPath $Pasta

    try {
        & $Maven clean verify

        if ($LASTEXITCODE -ne 0) {
            throw "Falha ao compilar ou testar: $Pasta"
        }
    }
    finally {
        Pop-Location
    }
}

Compilar $Usuarios
Compilar (Join-Path $Raiz "Log")
Compilar (Join-Path $Raiz "TestDrive")

$Destino = Join-Path $Raiz "empacotamento\servicos"

New-Item -ItemType Directory -Path $Destino -Force | Out-Null

Copy-Item `
    -LiteralPath (Join-Path $Usuarios "target\gerencia-usuarios.jar") `
    -Destination $Destino `
    -Force

Copy-Item `
    -LiteralPath (Join-Path $Raiz "Log\target\log.jar") `
    -Destination $Destino `
    -Force

Copy-Item `
    -LiteralPath (Join-Path $Raiz "TestDrive\target\testdrive.jar") `
    -Destination $Destino `
    -Force

Compilar $Raiz

Add-Type -AssemblyName System.IO.Compression.FileSystem

$Entrega = Join-Path $Raiz "target\lojacarro.jar"
$Zip = [IO.Compression.ZipFile]::OpenRead($Entrega)

try {
    foreach ($Nome in @(
        "log.jar",
        "gerencia-usuarios.jar",
        "testdrive.jar"
    )) {
        if ($null -eq $Zip.GetEntry("BOOT-INF/classes/servicos/$Nome")) {
            throw "Entrega incompleta: $Nome nao foi incluido."
        }
    }
}
finally {
    $Zip.Dispose()
}

Write-Host "Entrega gerada: $Entrega"
Write-Host "No servidor: java -jar lojacarro.jar"