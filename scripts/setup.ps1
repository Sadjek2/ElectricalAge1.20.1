<#
.SYNOPSIS
    Устанавливает и проверяет общие инструменты для разработки и сборки ElectricalAge (1.20.1 Forge).
.DESCRIPTION
    1. Проверяет Git, JDK 17, Python 3 и GitHub CLI (gh), при отсутствии устанавливает через winget (если не передан -CheckOnly).
    2. При необходимости клонирует референсные репозитории:
       - ElectricalAge 1.7.10 (форк TheBuilderBoy76) в reference/eln-1.7.10/
       - ElectricalAge 2 (1.20.1 Forge, технический справочник) в reference/eln2/
    3. Прогревает Gradle Wrapper и запускает unit-тесты (если не передан -SkipTest).
#>
[CmdletBinding()]
param(
    [switch]$CheckOnly,
    [switch]$SkipTest
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$References = @(
    @{
        Name = "ELN 1.7.10 (TheBuilderBoy76/ElectricalAge)"
        Dir  = Join-Path $RepoRoot "reference\eln-1.7.10"
        Repo = "https://github.com/TheBuilderBoy76/ElectricalAge.git"
    },
    @{
        Name = "ELN2 1.20.1 (age-series/ElectricalAge2)"
        Dir  = Join-Path $RepoRoot "reference\eln2"
        Repo = "https://github.com/age-series/ElectricalAge2.git"
    }
)

function Write-Step([string]$Message) {
    Write-Host "`n==> $Message" -ForegroundColor Cyan
}

function Test-Command([string]$Name) {
    return $null -ne (Get-Command $Name -ErrorAction SilentlyContinue)
}

function Install-WithWinget([string]$PackageId, [string]$DisplayName) {
    if ($CheckOnly) {
        Write-Warning "$DisplayName не найден (режим -CheckOnly, установка пропущена)."
        return
    }
    if (-not (Test-Command "winget")) {
        throw "$DisplayName не найден, а winget недоступен. Установите $DisplayName вручную."
    }
    Write-Host "Устанавливаю $DisplayName ($PackageId)..." -ForegroundColor Yellow
    winget install -e --id $PackageId --accept-source-agreements --accept-package-agreements
}

Write-Step "1. Проверка Git"
if (-not (Test-Command "git")) {
    Install-WithWinget -PackageId "Git.Git" -DisplayName "Git"
} else {
    Write-Host "OK: $(git --version)" -ForegroundColor Green
}

Write-Step "2. Проверка Java 17 (JDK)"
$hasJava17 = $false
$jdk17Paths = @(
    "C:\Program Files\Eclipse Adoptium\jdk-17*",
    "C:\Program Files\Java\jdk-17*",
    "C:\Program Files\Microsoft\jdk-17*",
    "$env:USERPROFILE\.gradle\jdks\*17*"
) | ForEach-Object { Get-Item $_ -ErrorAction SilentlyContinue }

if ($jdk17Paths) {
    $hasJava17 = $true
    Write-Host "OK: найден JDK 17 ($($jdk17Paths[0].FullName))" -ForegroundColor Green
} elseif (Test-Command "java") {
    $javaVer = (cmd /c "java -version 2>&1" | Select-Object -First 1)
    if ($javaVer -match '"17\.') {
        $hasJava17 = $true
        Write-Host "OK: $javaVer" -ForegroundColor Green
    } else {
        Write-Warning "В PATH найдена Java ($javaVer), но для Forge 1.20.1 рекомендуется JDK 17 (Gradle Toolchain скачает его автоматически при необходимости)."
        $hasJava17 = $true
    }
}
if (-not $hasJava17) {
    Install-WithWinget -PackageId "EclipseAdoptium.Temurin.17.JDK" -DisplayName "Eclipse Temurin JDK 17"
}

Write-Step "3. Проверка Python 3 (для скриптов графа и релизов)"
if (-not (Test-Command "python")) {
    Install-WithWinget -PackageId "Python.Python.3.12" -DisplayName "Python 3.12"
} else {
    Write-Host "OK: $(python --version)" -ForegroundColor Green
}

Write-Step "4. Проверка GitHub CLI (gh)"
$ghCmd = Get-Command "gh" -ErrorAction SilentlyContinue
if (-not $ghCmd -and (Test-Path "C:\Program Files\GitHub CLI\gh.exe")) {
    $ghCmd = "C:\Program Files\GitHub CLI\gh.exe"
}
if (-not $ghCmd) {
    Install-WithWinget -PackageId "GitHub.cli" -DisplayName "GitHub CLI"
} else {
    $ghVer = (& $ghCmd --version | Select-Object -First 1)
    Write-Host "OK: $ghVer" -ForegroundColor Green
}

Write-Step "5. Проверка референсных исходников (reference/eln-1.7.10 и reference/eln2)"
foreach ($ref in $References) {
    if (-not (Test-Path $ref.Dir)) {
        if ($CheckOnly) {
            Write-Warning "Каталог $($ref.Dir) отсутствует (режим -CheckOnly)."
        } else {
            New-Item -ItemType Directory -Force -Path (Split-Path -Parent $ref.Dir) | Out-Null
            Write-Host "Клонирую $($ref.Name) в $($ref.Dir)..." -ForegroundColor Yellow
            git clone --depth 1 $ref.Repo $ref.Dir
            Write-Host "OK: $($ref.Name) развёрнут" -ForegroundColor Green
        }
    } else {
        Write-Host "OK: $($ref.Dir) уже существует" -ForegroundColor Green
    }
}

if (-not $CheckOnly -and -not $SkipTest) {
    Write-Step "6. Проверка сборки и unit-тестов Gradle"
    Push-Location $RepoRoot
    try {
        & .\gradlew.bat test --no-daemon
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle test завершился с кодом $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }
}

Write-Host "`nГотово! Окружение ElectricalAge 1.20.1 проверено." -ForegroundColor Green
