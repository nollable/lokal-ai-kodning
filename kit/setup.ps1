<#
  setup.ps1: skapar hela grunden för portfolio-api automatiskt.

  Kör från valfri plats:
    powershell -ExecutionPolicy Bypass -File <sökväg-till-kit>\setup.ps1

  Gör: kontrollerar Java 25/Docker, hämtar projektet från start.spring.io, kopierar in
  agentfilerna och skelettet, patchar pom.xml/huvudklass/Testcontainers, kör mvnw verify,
  skapar git-repo med main + agent/v1 och (om du vill) ett privat GitHub-repo via gh.
#>
param(
    [string]$Target = 'C:\dev\kson-portfolio-api'
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
[Console]::OutputEncoding = [Text.Encoding]::UTF8
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$Kit = $PSScriptRoot
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)

function Step([string]$m) { Write-Host "`n==> $m" -ForegroundColor Cyan }
function Read-Utf8([string]$p) { [IO.File]::ReadAllText($p, [Text.Encoding]::UTF8) }
function Write-Utf8([string]$p, [string]$c) { [IO.File]::WriteAllText($p, $c, $Utf8NoBom) }

function Get-JavaMajor([string]$javaExe) {
    $old = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    try { $out = (& cmd /c "`"$javaExe`" -version 2>&1") -join ' ' } finally { $ErrorActionPreference = $old }
    $m = [regex]::Match($out, 'version "(\d+)')
    if ($m.Success) { return [int]$m.Groups[1].Value } else { return 0 }
}

function Test-NativeQuiet([scriptblock]$Block) {
    $old = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
    $global:LASTEXITCODE = 1
    try { & $Block *> $null } catch { $ErrorActionPreference = $old; return $false } finally { $ErrorActionPreference = $old }
    return ($LASTEXITCODE -eq 0)
}

# ---------- 1. Förkontroller ----------
Step 'Kontrollerar Java, Docker och git'
$javaMajor = Get-JavaMajor 'java'
if ($env:JAVA_HOME) {
    $homeMajor = Get-JavaMajor (Join-Path $env:JAVA_HOME 'bin\java.exe')
    if ($homeMajor -ne 0 -and $homeMajor -lt 25) {
        throw "JAVA_HOME pekar på Java $homeMajor ($env:JAVA_HOME). Maven använder JAVA_HOME. Peka om den till Temurin 25 och öppna en ny terminal."
    }
}
if ($javaMajor -lt 25) {
    throw "Java $javaMajor hittades. Installera Java 25: winget install EclipseAdoptium.Temurin.25.JDK  (öppna sedan en ny terminal)"
}
if (-not (Test-NativeQuiet { docker info })) { throw 'Docker svarar inte. Starta Docker Desktop.' }
if (-not (Test-NativeQuiet { git --version })) { throw 'git hittades inte.' }
if (Test-Path $Target) {
    if (@(Get-ChildItem -Force $Target).Count -gt 0) { throw "$Target finns redan och är inte tom. Ta bort eller byt namn på den först." }
}

# ---------- 2. Hämta projekt från start.spring.io ----------
Step 'Hämtar senaste Spring Boot-version'
$meta = Invoke-RestMethod -Uri 'https://start.spring.io/metadata/client' -Headers @{ Accept = 'application/vnd.initializr.v2.2+json' }
$boot = $meta.bootVersion.default
Write-Host "Spring Boot $boot"

Step 'Genererar projektet'
$query = @(
    'type=maven-project', 'language=java', "bootVersion=$boot",
    'groupId=nu.kson', 'artifactId=portfolio-api', 'name=portfolio-api',
    'packageName=nu.kson.portfolio', 'packaging=jar', 'javaVersion=25',
    'configurationFileFormat=yaml',
    'dependencies=web,validation,data-jpa,postgresql,flyway,actuator,testcontainers'
) -join '&'
$tmp = Join-Path $env:TEMP ("kson-setup-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $tmp | Out-Null
$zip = Join-Path $tmp 'starter.zip'
Invoke-WebRequest -Uri "https://start.spring.io/starter.zip?$query" -OutFile $zip -UseBasicParsing
Expand-Archive -Path $zip -DestinationPath (Join-Path $tmp 'x')
$pomFile = Get-ChildItem -Path (Join-Path $tmp 'x') -Recurse -Filter 'pom.xml' | Select-Object -First 1
if ($null -eq $pomFile) { throw 'Hittade ingen pom.xml i det genererade projektet.' }

New-Item -ItemType Directory -Force -Path $Target | Out-Null
Copy-Item -Path (Join-Path $pomFile.DirectoryName '*') -Destination $Target -Recurse -Force

# ---------- 3. Kopiera in agentfiler och skelett ----------
Step 'Kopierar agentfiler och skelett'
foreach ($f in 'AGENTS.md', 'SPEC.md', 'PLAN.md', 'run-loop.ps1', '.aider.conf.yml', '.aider.model.settings.yml') {
    Copy-Item -Path (Join-Path $Kit $f) -Destination $Target -Force
}
Copy-Item -Path (Join-Path $Kit 'skeleton\*') -Destination $Target -Recurse -Force
$wf = Join-Path $Target '.github\workflows'
New-Item -ItemType Directory -Force -Path $wf | Out-Null
Copy-Item -Path (Join-Path $Kit 'ci.yml') -Destination (Join-Path $wf 'ci.yml') -Force
$props = Join-Path $Target 'src\main\resources\application.properties'
if (Test-Path $props) { Remove-Item $props }

# ---------- 4. Patcha filer ----------
Step 'Patchar pom.xml, huvudklass och TestcontainersConfiguration'
$pomPath = Join-Path $Target 'pom.xml'
$pom = Read-Utf8 $pomPath
$extraDeps = @'
<dependencies>
		<dependency>
			<groupId>com.tngtech.archunit</groupId>
			<artifactId>archunit-junit5</artifactId>
			<version>1.4.2</version>
			<scope>test</scope>
		</dependency>
		<dependency>
			<groupId>org.wiremock</groupId>
			<artifactId>wiremock-standalone</artifactId>
			<version>3.13.2</version>
			<scope>test</scope>
		</dependency>
'@
$pom = ([regex]'<dependencies>').Replace($pom, $extraDeps.TrimEnd(), 1)
Write-Utf8 $pomPath $pom

$mainClass = Get-ChildItem -Path (Join-Path $Target 'src\main\java') -Recurse -Filter '*Application.java' | Select-Object -First 1
$src = Read-Utf8 $mainClass.FullName
if ($src -notmatch 'ConfigurationPropertiesScan') {
    $src = $src.Replace('import org.springframework.boot.autoconfigure.SpringBootApplication;',
        "import org.springframework.boot.autoconfigure.SpringBootApplication;`nimport org.springframework.boot.context.properties.ConfigurationPropertiesScan;")
    $src = $src.Replace('@SpringBootApplication', "@ConfigurationPropertiesScan`n@SpringBootApplication")
    Write-Utf8 $mainClass.FullName $src
}
if ($mainClass.BaseName -ne 'PortfolioApiApplication') {
    Write-Warning "Huvudklassen heter $($mainClass.BaseName), inte PortfolioApiApplication. Uppdatera namnet i SPEC.md."
}

$tcFile = Get-ChildItem -Path (Join-Path $Target 'src\test\java') -Recurse -Filter 'TestcontainersConfiguration.java' | Select-Object -First 1
if ($null -eq $tcFile) { throw 'TestcontainersConfiguration.java genererades inte. Kontrollera att Testcontainers valdes.' }
$tc = Read-Utf8 $tcFile.FullName
$tc = [regex]::Replace($tc, '(?m)^class TestcontainersConfiguration', 'public class TestcontainersConfiguration')
Write-Utf8 $tcFile.FullName $tc

$gi = Join-Path $Target '.gitignore'
$giExtra = "`n# agentloop`n.loop/`nPAUSE`n.aider.chat.history.md`n.aider.input.history`n.aider.tags.cache.v*/`n.env`n"
[IO.File]::AppendAllText($gi, $giExtra, $Utf8NoBom)

# ---------- 5. Verifiera ----------
Step 'Kör mvnw verify (första gången laddas beroenden och Postgres-image ner)'
Push-Location $Target
try {
    & .\mvnw.cmd -B verify
    if ($LASTEXITCODE -ne 0) { throw 'mvnw verify misslyckades. Klistra in felet i chatten.' }

    # ---------- 6. Git ----------
    Step 'Skapar git-repo'
    & git init -b main
    & git add -A
    & git commit -q -m "Skeleton: Spring Boot $boot, ArchUnit, agentloop"
    if ($LASTEXITCODE -ne 0) { throw 'git commit misslyckades (är user.name och user.email satta?).' }

    if (Test-NativeQuiet { gh auth status }) {
        $answer = Read-Host 'Skapa privat GitHub-repo kson-portfolio-api nu med gh? (j/n)'
        if ($answer -eq 'j') {
            & gh repo create kson-portfolio-api --private --source . --remote origin --push
        }
    } else {
        Write-Host 'gh saknas eller är inte inloggad: skapa repot på github.com och koppla det (se SETUP.md).' -ForegroundColor Yellow
    }

    & git switch -c agent/v1
    if (Test-NativeQuiet { git remote get-url origin }) { & git push -u origin agent/v1 }
}
finally { Pop-Location }

Remove-Item -Recurse -Force $tmp
Step "Klart! Projektet ligger i $Target på branch agent/v1."
Write-Host 'Pilot: cd ' $Target '; powershell -ExecutionPolicy Bypass -File .\run-loop.ps1 -MaxTasks 1 -NoPush'
