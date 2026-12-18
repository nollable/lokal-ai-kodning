<#
  run-loop.ps1: kör PLAN.md task för task med aider + lokal modell (Ollama).

  Användning (från repots rot, på en arbetsbranch, t.ex. agent/v1):
    powershell -ExecutionPolicy Bypass -File .\run-loop.ps1                      # kör alla tasks
    powershell -ExecutionPolicy Bypass -File .\run-loop.ps1 -MaxTasks 1          # bara en task
    powershell -ExecutionPolicy Bypass -File .\run-loop.ps1 -NoPush              # pusha inte
    powershell -ExecutionPolicy Bypass -File .\run-loop.ps1 -NtfyTopic mitt-ämne # pushnotiser till mobilen

  Paus:      New-Item PAUSE   (loopen stannar efter pågående task)
  Fortsätt:  Remove-Item PAUSE; kör skriptet igen
  Ctrl+C:    går bra. Nästa start sparar eventuella ändringar i .loop\ och städar automatiskt.

  Självläkning och skydd (se LOOP.md för förklaringar):
    - flyttar filer som modellen skrivit på fel sökväg, tar bort felplacerade filer ur git
    - sparar och städar smutsig arbetsyta automatiskt
    - tidsgräns för aider och Maven, så att inget kan hänga för evigt
    - väntar in Docker och Ollama om de försvinner, utan att bränna försök
    - kontrollerar att testerna faktiskt kördes och att det finns tillräckligt många
    - håller datorn vaken, skriver statistik, kan skicka notiser
#>
param(
    [int]$MaxTasks = 100,
    [int]$MaxAttempts = 5,
    [int]$AiderTimeoutMinutes = 30,
    [int]$VerifyTimeoutMinutes = 15,
    [int]$InfraWaitMinutes = 15,
    [string]$NtfyTopic = '',
    [switch]$NoPush
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
[Console]::OutputEncoding = [Text.Encoding]::UTF8

$Root = $PSScriptRoot
Set-Location $Root
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$PlanPath = Join-Path $Root 'PLAN.md'
$LoopDir = Join-Path $Root '.loop'
$TaskFile = Join-Path $LoopDir 'current-task.md'
$FailureFile = Join-Path $LoopDir 'last-failure.txt'
$VerifyLog = Join-Path $LoopDir 'verify.log'
$RunLog = Join-Path $LoopDir 'run.log'
$StatsFile = Join-Path $LoopDir 'stats.csv'
$HistFile = Join-Path $Root '.aider.chat.history.md'
$BlocksDir = Join-Path $Root 'blocks'
$TodoMarker = 'TODO(loop)'
New-Item -ItemType Directory -Force -Path $LoopDir | Out-Null

# ======================================================================
# Grundfunktioner
# ======================================================================

function Write-Log([string]$Message) {
    $line = '[{0}] {1}' -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $Message
    Write-Host $line -ForegroundColor Cyan
    [IO.File]::AppendAllText($RunLog, $line + "`r`n", $Utf8NoBom)
}

function Format-Duration([TimeSpan]$t) {
    '{0:00}:{1:00}:{2:00}' -f [int][math]::Floor($t.TotalHours), $t.Minutes, $t.Seconds
}

function Send-Notify([string]$Message) {
    # Pushnotis via ntfy.sh om -NtfyTopic är satt. Fel här får aldrig stoppa loopen.
    if ([string]::IsNullOrWhiteSpace($NtfyTopic)) { return }
    try {
        Invoke-RestMethod -Method Post -Uri "https://ntfy.sh/$NtfyTopic" `
            -Body ([Text.Encoding]::UTF8.GetBytes("kson-loop: $Message")) -TimeoutSec 10 | Out-Null
    } catch { Write-Log "Kunde inte skicka notis: $($_.Exception.Message)" }
}

function Invoke-Git {
    # Kör git utan att fånga stderr (undviker PowerShell 5.1-felet med native stderr).
    & git @args
    if ($LASTEXITCODE -ne 0) { throw "git $($args -join ' ') misslyckades (exit $LASTEXITCODE)" }
}

function Get-GitOutput {
    $out = & git @args
    if ($LASTEXITCODE -ne 0) { throw "git $($args -join ' ') misslyckades (exit $LASTEXITCODE)" }
    return $out
}

function Test-NativeQuiet([scriptblock]$Block) {
    # Kör ett native-kommando tyst och returnerar om det lyckades.
    $old = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    $global:LASTEXITCODE = 1
    try { & $Block *> $null } catch { $ErrorActionPreference = $old; return $false }
    finally { $ErrorActionPreference = $old }
    return ($LASTEXITCODE -eq 0)
}

function Invoke-Timed([string]$Exe, [string[]]$ArgList, [int]$TimeoutMinutes, [string]$What) {
    # Startar en process i samma fönster med tidsgräns. Returnerar exitkod, eller -1 vid timeout.
    $quoted = foreach ($a in $ArgList) {
        if ($a -match '[\s"]') { '"' + ($a -replace '"', '\"') + '"' } else { $a }
    }
    $p = Start-Process -FilePath $Exe -ArgumentList ($quoted -join ' ') -NoNewWindow -PassThru -WorkingDirectory $Root
    $null = $p.Handle   # krävs för att ExitCode ska bli korrekt i PowerShell 5.1
    if (-not $p.WaitForExit($TimeoutMinutes * 60 * 1000)) {
        Test-NativeQuiet { taskkill /PID $p.Id /T /F } | Out-Null
        Write-Log "$What tog längre än $TimeoutMinutes min och avbröts."
        return -1
    }
    $p.WaitForExit()
    return $p.ExitCode
}

# ======================================================================
# Infrastruktur: Docker, Ollama, vaken dator
# ======================================================================

function Test-Docker { Test-NativeQuiet { docker info } }

function Test-Ollama {
    try { Invoke-WebRequest -Uri 'http://127.0.0.1:11434/api/tags' -UseBasicParsing -TimeoutSec 5 | Out-Null; return $true }
    catch { return $false }
}

function Wait-Infra {
    # Väntar in Docker och Ollama i upp till $InfraWaitMinutes. Kastar fel om de inte kommer tillbaka.
    $deadline = (Get-Date).AddMinutes($InfraWaitMinutes)
    $warned = $false
    while ($true) {
        $docker = Test-Docker
        $ollama = Test-Ollama
        if ($docker -and $ollama) {
            if ($warned) { Write-Log 'Docker och Ollama svarar igen. Fortsätter.' }
            return
        }
        if (-not $warned) {
            $missing = @(); if (-not $docker) { $missing += 'Docker' }; if (-not $ollama) { $missing += 'Ollama' }
            Write-Log "$($missing -join ' och ') svarar inte. Väntar upp till $InfraWaitMinutes min ..."
            Send-Notify "$($missing -join ' och ') svarar inte, loopen väntar."
            $warned = $true
        }
        if ((Get-Date) -gt $deadline) { throw 'Docker eller Ollama kom inte tillbaka. Starta dem och kör skriptet igen.' }
        Start-Sleep -Seconds 30
    }
}

Add-Type -Namespace KsonLoop -Name Power -MemberDefinition @'
[System.Runtime.InteropServices.DllImport("kernel32.dll")]
public static extern uint SetThreadExecutionState(uint esFlags);
'@
function Set-KeepAwake([bool]$On) {
    # ES_CONTINUOUS | ES_SYSTEM_REQUIRED: datorn somnar inte medan loopen kör (skärmen får släckas).
    if ($On) { [KsonLoop.Power]::SetThreadExecutionState([uint32]2147483649) | Out-Null }
    else { [KsonLoop.Power]::SetThreadExecutionState([uint32]2147483648) | Out-Null }
}

# ======================================================================
# Git-städning och självläkning
# ======================================================================

function Get-ChangedFiles {
    $lines = Get-GitOutput status --porcelain --untracked-files=all
    $files = @()
    foreach ($line in @($lines)) {
        if ([string]::IsNullOrWhiteSpace($line)) { continue }
        $path = $line.Substring(3)
        if ($path -match ' -> ') { $path = ($path -split ' -> ')[1] }
        $files += $path.Trim().Trim('"')
    }
    return $files
}

function Reset-ToHead {
    Invoke-Git reset --hard HEAD -q
    Invoke-Git clean -fdq
}

function Save-Backup([string]$Name) {
    # Sparar alla ändringar (även nya filer) som en diff innan städning, så att inget går förlorat.
    Invoke-Git add -A
    & cmd /c "git diff --cached HEAD > .loop\$Name.diff"
    Write-Log "Sparade ändringarna i .loop\$Name.diff"
}

function Remove-StrayFiles {
    # Källfiler direkt i rotmappen är alltid fel (modellen skrev bara filnamnet). Ta bort dem ur git.
    $stray = @(Get-GitOutput ls-files | Where-Object { $_ -notmatch '/' -and $_ -match '\.(java|sql)$' })
    if ($stray.Count -gt 0) {
        Invoke-Git rm -q -- @stray
        Invoke-Git commit -q -m "Loop: remove stray files"
        Write-Log "Tog bort felplacerade filer ur git: $($stray -join ', ')"
    }
}

function Get-HistoryLineCount {
    if (Test-Path $HistFile) { return [IO.File]::ReadAllLines($HistFile, [Text.Encoding]::UTF8).Length }
    return 0
}

function Restore-FromHistory($Task, [int]$FromLine) {
    # Om en taskfil är tom efter aider: leta upp kodblocket för filen i aiders svar och skriv in det.
    # Behövs när modellen bara skriver filnamnet och aider därför inte tillämpar koden.
    if (-not (Test-Path $HistFile)) { return }
    $lines = [IO.File]::ReadAllLines($HistFile, [Text.Encoding]::UTF8)
    if ($FromLine -ge $lines.Length) { return }
    foreach ($f in $Task.Files) {
        $full = Join-Path $Root $f
        if ((Test-Path $full) -and ((Get-Item $full).Length -gt 0) -and -not (Test-HasTodo $full)) { continue }
        $names = @($f, $f.Replace('/', '\'), [IO.Path]::GetFileName($f))
        $found = $null
        for ($i = $FromLine; $i -lt $lines.Length - 1; $i++) {
            $name = $lines[$i].Trim().Trim('`', '*', ':').Trim()
            if ($names -notcontains $name) { continue }
            if ($lines[$i + 1] -notmatch '^\s*`{3,}') { continue }
            $buf = New-Object System.Collections.Generic.List[string]
            $j = $i + 2
            while ($j -lt $lines.Length -and $lines[$j] -notmatch '^\s*`{3,}\s*$') { $buf.Add($lines[$j]); $j++ }
            $found = $buf
            $i = $j
        }
        if ($null -eq $found -or $found.Count -eq 0) { continue }
        $text = $found -join "`n"
        if ($text -match '<<<<<<< SEARCH') {
            $m = [regex]::Match($text, '(?s)=======\r?\n(.*?)(?:\r?\n>>>>>>> REPLACE|$)')
            if (-not $m.Success) { continue }
            $text = $m.Groups[1].Value
        }
        if ($f -like '*.java' -and ($text -notmatch '\b(class|interface|enum|record)\b' -or $text -notmatch '(?m)^\s*package\s')) { continue }
        if ($text.Contains($TodoMarker)) { continue }
        [IO.File]::WriteAllText($full, $text.TrimEnd() + "`n", $Utf8NoBom)
        Write-Log "Räddade $f från aiders svar (modellen skrev bara filnamnet)"
    }
}

function Clear-JavaFiles($Task) {
    # Tvättar bort markdown-rester (```-rader, förklarande text) runt koden i taskens Java-filer.
    foreach ($f in $Task.Files) {
        if ($f -notlike '*.java') { continue }
        $full = Join-Path $Root $f
        if (-not (Test-Path $full) -or (Get-Item $full).Length -eq 0) { continue }
        $lines = [IO.File]::ReadAllLines($full, [Text.Encoding]::UTF8)
        $hasFence = @($lines | Where-Object { $_ -match '^\s*`{3,}' }).Count -gt 0
        $firstCode = @($lines | Where-Object { $_.Trim() -ne '' } | Select-Object -First 1)
        $startsOk = $firstCode.Count -gt 0 -and $firstCode[0] -match '^\s*(package|import|/[/*]|@|public|final|class|interface|enum|record)'
        if (-not $hasFence -and $startsOk) { continue }
        $start = -1; $end = -1
        for ($i = 0; $i -lt $lines.Length; $i++) { if ($lines[$i] -match '^\s*package\s') { $start = $i; break } }
        for ($i = $lines.Length - 1; $i -ge 0; $i--) { if ($lines[$i] -match '^\}\s*$') { $end = $i; break } }
        if ($start -lt 0 -or $end -le $start) { Write-Log "Kunde inte tvätta $f"; continue }
        $clean = $lines[$start..$end] | Where-Object { $_ -notmatch '^\s*`{3,}' }
        [IO.File]::WriteAllText($full, (($clean -join "`n") + "`n"), $Utf8NoBom)
        Write-Log "Tvättade bort markdown-rester i $f"
    }
}

function Test-HasTodo([string]$Path) {
    if (-not (Test-Path $Path)) { return $false }
    return ([IO.File]::ReadAllText($Path, [Text.Encoding]::UTF8)).Contains($TodoMarker)
}

function Copy-Blocks($Task) {
    # Lägger in byggstenar (skelett) för taskens filer och de givna testerna från blocks\.
    $n = 0
    foreach ($f in $Task.Files) {
        $src = Join-Path $BlocksDir $f
        $dst = Join-Path $Root $f
        if (-not (Test-Path $src)) { continue }
        if ((Test-Path $dst) -and ((Get-Item $dst).Length -gt 0)) { continue }
        New-Item -ItemType Directory -Force -Path (Split-Path $dst -Parent) | Out-Null
        Copy-Item -Force $src $dst; $n++
    }
    foreach ($g in $Task.Given) {
        $src = Join-Path $BlocksDir $g
        $dst = Join-Path $Root $g
        if (-not (Test-Path $src)) { throw "Givet test saknas i blocks\: $g" }
        New-Item -ItemType Directory -Force -Path (Split-Path $dst -Parent) | Out-Null
        Copy-Item -Force $src $dst; $n++
    }
    if ($n -gt 0) { Write-Log "Lade in $n byggstenar/givna tester" }
}

function Restore-GivenTests($Task) {
    # Givna tester får aldrig ändras av modellen: återställ dem om de ändrats.
    foreach ($g in $Task.Given) {
        $src = Join-Path $BlocksDir $g
        $dst = Join-Path $Root $g
        $same = (Test-Path $dst) -and ([IO.File]::ReadAllText($src) -eq [IO.File]::ReadAllText($dst))
        if (-not $same) { Copy-Item -Force $src $dst; Write-Log "Återställde givet test $g (modellen hade ändrat det)" }
    }
}

function Write-Help($Task, [string]$Reason) {
    # Kort sammanfattning när loopen ger upp, så att felsökning går snabbt.
    $runLines = @(Get-Content $RunLog -Encoding UTF8 | Where-Object { $_ -match [regex]::Escape($Task.Id) } | Select-Object -Last 25)
    $failure = if (Test-Path $FailureFile) { [IO.File]::ReadAllText($FailureFile) } else { '' }
    $fence = '```'
    $nlw = "`r`n"
    $files = (@($Task.Files) + @($Task.Given) | ForEach-Object { "- $_" }) -join $nlw
    $text = "# HELP: $($Task.Id) $($Task.Title)$nlw$nlw" +
            "Loopen gav upp efter $MaxAttempts försök.$nlw$nlw" +
            "## Senaste felet$nlw$Reason$nlw$fence$nlw$failure$nlw$fence$nlw$nlw" +
            "## Taskens filer$nlw$files$nlw$nlw" +
            "## Loggrader för tasken$nlw$fence$nlw$($runLines -join $nlw)$nlw$fence$nlw$nlw" +
            "Försöken finns sparade i .loop\$($Task.Id)-failed.diff och .loop\$($Task.Id)-attempt*-verify.log$nlw"
    [IO.File]::WriteAllText((Join-Path $LoopDir 'HELP.md'), $text, $Utf8NoBom)
    Write-Log 'Skrev .loop\HELP.md med en sammanfattning av problemet.'
}

function Repair-MisplacedFiles($Task) {
    # Flyttar filer som hamnat på fel sökväg (t.ex. bara filnamnet i roten) till sökvägen tasken anger.
    $allowed = @($Task.Files | ForEach-Object { $_.Replace('\', '/') })
    $changed = @(Get-ChangedFiles)
    Write-Log "Efter aider: $($changed.Count) ändrade filer: $($changed -join ', ')"
    foreach ($c in $changed) {
        $cn = $c.Replace('\', '/')
        if ($allowed -contains $cn) { continue }
        $leaf = [IO.Path]::GetFileName($cn)
        $src = Join-Path $Root ($cn.Replace('/', '\'))
        if (-not (Test-Path -LiteralPath $src -PathType Leaf)) { continue }
        $target = $null
        foreach ($al in $allowed) { if ([IO.Path]::GetFileName($al) -eq $leaf) { $target = $al; break } }
        if ($null -eq $target) {
            # Filnamnet matchar inget (t.ex. "java" från kodblockets språk). Gissa via klassnamnet i innehållet.
            $content = [IO.File]::ReadAllText($src, [Text.Encoding]::UTF8)
            $cm = [regex]::Match($content, '(?m)^\s*(?:public\s+)?(?:final\s+|abstract\s+)*(?:class|interface|enum|record)\s+(\w+)')
            if ($cm.Success) {
                foreach ($al in $allowed) { if ([IO.Path]::GetFileNameWithoutExtension($al) -eq $cm.Groups[1].Value) { $target = $al; break } }
            }
        }
        if ($null -eq $target -and $cn -like '*.java' -and $cn -notlike 'src/*') {
            # En Java-fil utanför src/ som inte hör till tasken: modellen har hittat på en egen kopia av en befintlig klass.
            Remove-Item -Force -LiteralPath $src
            Test-NativeQuiet { git rm -q --cached --ignore-unmatch -- $cn } | Out-Null
            Write-Log "Tog bort påhittad fil utanför src/: $cn"
            continue
        }
        if ($null -eq $target) {
            if ([IO.Path]::GetExtension($cn) -eq '' -and $cn -notmatch '/') {
                Remove-Item -Force -LiteralPath $src
                Test-NativeQuiet { git rm -q --cached --ignore-unmatch -- $cn } | Out-Null
                Write-Log "Tog bort skräpfil $cn (inget filnamn modellen kunde menat)"
            } else { Write-Log "Ingen matchande taskfil för $cn" }
            continue
        }
        $dst = Join-Path $Root ($target.Replace('/', '\'))
        if ((Test-Path -LiteralPath $dst) -and ((Get-Item -LiteralPath $dst).Length -gt 0) -and -not (Test-HasTodo $dst)) {
            Write-Log "Flyttar inte $cn, $target har redan innehåll"; continue
        }
        Copy-Item -Force -LiteralPath $src -Destination $dst
        Remove-Item -Force -LiteralPath $src
        # aider har ofta redan lagt filen i gits staging-yta: plocka bort den därifrån också.
        Test-NativeQuiet { git rm -q --cached --ignore-unmatch -- $cn } | Out-Null
        Write-Log "Flyttade felplacerad fil $cn till $target"
    }
}

# ======================================================================
# Plan och kontroller
# ======================================================================

function Get-NextTask {
    $plan = [IO.File]::ReadAllText($PlanPath, [Text.Encoding]::UTF8)
    $heads = [regex]::Matches($plan, '(?m)^### \[ \] (T\d+): (.+?)\r?$')
    if ($heads.Count -eq 0) { return $null }
    $m = $heads[0]
    $next = [regex]::Match($plan.Substring($m.Index + $m.Length), '(?m)^### ')
    $end = if ($next.Success) { $m.Index + $m.Length + $next.Index } else { $plan.Length }
    $block = $plan.Substring($m.Index, $end - $m.Index).TrimEnd("`r", "`n", '-', ' ')

    $files = @()
    $fm = [regex]::Match($block, '\*\*Files:\*\*\r?\n((?:- `[^`]+`\r?\n?)+)')
    if ($fm.Success) { $files = @([regex]::Matches($fm.Groups[1].Value, '`([^`]+)`') | ForEach-Object { $_.Groups[1].Value }) }
    $reads = @()
    $rm = [regex]::Match($block, '\*\*Read:\*\*\r?\n((?:- `[^`]+`\r?\n?)+)')
    if ($rm.Success) { $reads = @([regex]::Matches($rm.Groups[1].Value, '`([^`]+)`') | ForEach-Object { $_.Groups[1].Value }) }
    $given = @()
    $gm = [regex]::Match($block, '\*\*Given tests:\*\*\r?\n((?:- `[^`]+`\r?\n?)+)')
    if ($gm.Success) { $given = @([regex]::Matches($gm.Groups[1].Value, '`([^`]+)`') | ForEach-Object { $_.Groups[1].Value }) }
    $behaviours = 0
    $bm = [regex]::Match($block, '\*\*Behaviours[^\n]*\n((?:- [^\n]*\n?)+)')
    if ($bm.Success) { $behaviours = [regex]::Matches($bm.Groups[1].Value, '(?m)^- ').Count }

    if ($files.Count -eq 0 -and $given.Count -eq 0) { throw "Task $($m.Groups[1].Value) saknar **Files:**-lista i PLAN.md" }
    return [pscustomobject]@{
        Id         = $m.Groups[1].Value
        Title      = $m.Groups[2].Value.Trim()
        Block      = $block
        Files      = $files
        Reads      = $reads
        Behaviours = $behaviours
        Given      = $given
        TestFiles  = @(@($files) + @($given) | Where-Object { $_ -like 'src/test/java/*Test.java' })
    }
}

function Set-TaskDone([string]$Id) {
    $plan = [IO.File]::ReadAllText($PlanPath, [Text.Encoding]::UTF8)
    $plan = ([regex]"(?m)^### \[ \] ${Id}:").Replace($plan, "### [x] ${Id}:", 1)
    [IO.File]::WriteAllText($PlanPath, $plan, $Utf8NoBom)
}

function Test-TaskGuard($Task) {
    # Körs före bygget. Returnerar $null om allt är ok, annars en felbeskrivning till modellen.
    $allowed = @(@($Task.Files) + @($Task.Given) | ForEach-Object { $_.Replace('\', '/') })
    $outside = @(Get-ChangedFiles | Where-Object { $allowed -notcontains $_.Replace('\', '/') })
    if ($outside.Count -gt 0) {
        return "You changed files that are NOT listed for this task: $($outside -join ', '). Only edit the files listed for the task, using their full paths."
    }
    $testCount = 0
    foreach ($g in $Task.Given) { $testCount += [regex]::Matches([IO.File]::ReadAllText((Join-Path $Root $g)), '@Test\b').Count }
    foreach ($f in $Task.Files) {
        $full = Join-Path $Root $f
        if (-not (Test-Path $full)) { return "Required file was not created: $f" }
        if ((Get-Item $full).Length -eq 0) { return "Required file is empty: $f" }
        if (Test-HasTodo $full) { return "The file $f still contains $TodoMarker. Replace every $TodoMarker with working code and keep the existing signatures." }
        if ($Task.TestFiles -contains $f) {
            $content = [IO.File]::ReadAllText($full, [Text.Encoding]::UTF8)
            if ($content -match '@Disabled') { return "Test file uses @Disabled, which is forbidden: $f" }
            $tests = [regex]::Matches($content, '@Test\b').Count
            $asserts = [regex]::Matches($content, 'assertThat|assertThatThrownBy|assertThrows|andExpect|\.verify\(').Count
            if ($asserts -lt $tests) { return "Some tests in $f have no assertions. Every @Test method must assert something." }
            $testCount += $tests
        }
    }
    if ($Task.TestFiles.Count -gt 0 -and $testCount -lt $Task.Behaviours) {
        return "Too few tests: the task lists $($Task.Behaviours) behaviours but the test files contain only $testCount @Test methods. Write one test per listed behaviour."
    }
    return $null
}

function Test-TestsRan($Task) {
    # Körs efter grönt bygge. Kontrollerar i Surefire-rapporterna att varje testklass faktiskt kördes.
    foreach ($f in $Task.TestFiles) {
        $fqcn = $f.Substring('src/test/java/'.Length).Replace('.java', '').Replace('/', '.')
        $report = Join-Path $Root "target\surefire-reports\TEST-$fqcn.xml"
        if (-not (Test-Path $report)) { return "Test class $fqcn did not run. Check the package declaration and that the class has @Test methods." }
        [xml]$xml = Get-Content $report -Raw -Encoding UTF8
        $suite = $xml.DocumentElement
        $tests = 0; [int]::TryParse($suite.GetAttribute('tests'), [ref]$tests) | Out-Null
        $skipped = 0; [int]::TryParse($suite.GetAttribute('skipped'), [ref]$skipped) | Out-Null
        if ($tests -eq 0) { return "Test class $fqcn ran zero tests." }
        if ($skipped -gt 0) { return "Test class $fqcn has skipped tests, which is not allowed." }
    }
    return $null
}

function Invoke-Verify {
    # Kör hela bygget med tidsgräns. Returnerar 'ok', 'fail', 'timeout' eller 'infra'.
    $code = Invoke-Timed 'cmd.exe' @('/c', 'mvnw.cmd -B verify > .loop\verify.log 2>&1') $VerifyTimeoutMinutes 'Maven-bygget'
    if ($code -eq 0) { return 'ok' }
    if ($code -eq -1) { return 'timeout' }
    $log = if (Test-Path $VerifyLog) { [IO.File]::ReadAllText($VerifyLog) } else { '' }
    if ($log -match 'Could not find a valid Docker environment|Cannot connect to the Docker daemon|Previous attempts to find a Docker environment failed') { return 'infra' }
    return 'fail'
}

$KnownImports = @{
    'List' = 'java.util.List'; 'Map' = 'java.util.Map'; 'Set' = 'java.util.Set'; 'ArrayList' = 'java.util.ArrayList'
    'HashMap' = 'java.util.HashMap'; 'LinkedHashMap' = 'java.util.LinkedHashMap'; 'Optional' = 'java.util.Optional'
    'UUID' = 'java.util.UUID'; 'Objects' = 'java.util.Objects'; 'Collectors' = 'java.util.stream.Collectors'
    'Duration' = 'java.time.Duration'; 'Instant' = 'java.time.Instant'; 'Clock' = 'java.time.Clock'
    'ZoneOffset' = 'java.time.ZoneOffset'; 'ZoneId' = 'java.time.ZoneId'; 'URI' = 'java.net.URI'
    'Comparator' = 'java.util.Comparator'; 'Supplier' = 'java.util.function.Supplier'
}

function Repair-MissingImports($Task) {
    # Mekaniskt fel som modellen är dålig på: lägg själv till saknade standardimporter. Returnerar $true om något lades till.
    if (-not (Test-Path $VerifyLog)) { return $false }
    $lines = Get-Content $VerifyLog -Encoding UTF8
    $fixed = $false
    for ($i = 0; $i -lt $lines.Count - 1; $i++) {
        $m = [regex]::Match($lines[$i], '\[ERROR\] /?([A-Za-z]:/.+?\.java):\[\d+,\d+\] cannot find symbol')
        if (-not $m.Success) { continue }
        $s = [regex]::Match($lines[$i + 1], 'symbol:\s+(?:class|variable) (\w+)')
        if (-not $s.Success -or -not $KnownImports.ContainsKey($s.Groups[1].Value)) { continue }
        $path = $m.Groups[1].Value.Replace('/', '\')
        $rel = $path.Substring($Root.Length).TrimStart('\').Replace('\', '/')
        if (@(@($Task.Files) | Where-Object { $_ -eq $rel }).Count -eq 0) { continue }
        $import = "import $($KnownImports[$s.Groups[1].Value]);"
        $content = [IO.File]::ReadAllText($path, [Text.Encoding]::UTF8)
        if ($content.Contains($import)) { continue }
        $pm = [regex]::Match($content, '(?m)^package [^\r\n]+;\r?\n')
        if (-not $pm.Success) { continue }
        $content = $content.Insert($pm.Index + $pm.Length, "`n$import`n")
        [IO.File]::WriteAllText($path, $content, $Utf8NoBom)
        Write-Log "La till saknad import i ${rel}: $import"
        $fixed = $true
    }
    return $fixed
}

function Invoke-VerifyWithInfraRetry {
    # Om bygget faller på grund av Docker väntar vi in Docker och kör igen, utan att räkna det som modellens fel.
    for ($i = 0; $i -lt 3; $i++) {
        $r = Invoke-Verify
        if ($r -ne 'infra') { return $r }
        Write-Log 'Bygget föll på grund av Docker, inte koden. Väntar in Docker och kör igen.'
        Wait-Infra
    }
    throw 'Docker-fel tre gånger i rad. Kontrollera Docker Desktop.'
}

function Save-Failure([string]$Reason) {
    $text = "Previous attempt failed.`r`nReason: $Reason`r`n"
    if (Test-Path $VerifyLog) {
        $log = Get-Content $VerifyLog -Encoding UTF8
        $errors = @($log | Where-Object { $_ -match '\[ERROR\]|FAIL|Exception|expected|but was|at nu\.kson' } | Select-Object -First 80)
        if ($errors.Count -gt 0) { $text += "`r`nRelevant build output:`r`n" + ($errors -join "`r`n") }
    }
    [IO.File]::WriteAllText($FailureFile, $text, $Utf8NoBom)
}

function Write-Stats($Task, [string]$Result, [int]$Attempts, [TimeSpan]$Duration) {
    if (-not (Test-Path $StatsFile)) { [IO.File]::WriteAllText($StatsFile, "Task;Title;Result;Attempts;Minutes;Finished`r`n", $Utf8NoBom) }
    $row = '{0};{1};{2};{3};{4:0.0};{5}' -f $Task.Id, $Task.Title, $Result, $Attempts, $Duration.TotalMinutes, (Get-Date -Format 'yyyy-MM-dd HH:mm')
    [IO.File]::AppendAllText($StatsFile, $row + "`r`n", $Utf8NoBom)
}

# ======================================================================
# Start
# ======================================================================

$branch = (Get-GitOutput rev-parse --abbrev-ref HEAD).Trim()
if ($branch -in @('main', 'master')) { throw "Du står på '$branch'. Byt till en arbetsbranch först: git switch -c agent/v1" }

$aiderCmd = Get-Command aider -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
if ($null -eq $aiderCmd) { throw 'aider hittades inte i PATH.' }
$aiderExe = $aiderCmd.Source

Wait-Infra

if (@(Get-ChangedFiles).Count -gt 0) {
    Write-Log 'Ocommittade ändringar hittades (troligen en avbruten task). Sparar och städar automatiskt.'
    Save-Backup ("backup-" + (Get-Date -Format 'yyyyMMdd-HHmmss'))
    Reset-ToHead
}
Remove-StrayFiles

Write-Log 'Kontrollerar att bygget är grönt innan start ...'
if ((Invoke-VerifyWithInfraRetry) -ne 'ok') { throw "Bygget är rött innan loopen startar. Se $VerifyLog" }

$hasRemote = Test-NativeQuiet { git remote get-url origin }
$done = 0
$runStart = Get-Date
Set-KeepAwake $true

try {
    while ($done -lt $MaxTasks) {
        if (Test-Path (Join-Path $Root 'PAUSE')) { Write-Log 'PAUSE-fil hittad. Stoppar. Ta bort den och kör igen för att fortsätta.'; break }

        Remove-StrayFiles
        $task = Get-NextTask
        if ($null -eq $task) {
            Write-Log 'Alla tasks i PLAN.md är klara!'
            Send-Notify 'Alla tasks är klara!'
            break
        }

        Write-Log "=== $($task.Id): $($task.Title) ==="
        $taskStart = Get-Date
        [IO.File]::WriteAllText($TaskFile, $task.Block, $Utf8NoBom)
        if (Test-Path $FailureFile) { Remove-Item $FailureFile }
        foreach ($f in $task.Files) {
            New-Item -ItemType Directory -Force -Path (Split-Path (Join-Path $Root $f) -Parent) | Out-Null
        }

        $ok = $false
        $keepCode = $false
        $pathList = $task.Files -join ', '
        for ($attempt = 1; $attempt -le $MaxAttempts; $attempt++) {
            Wait-Infra
            Write-Log "$($task.Id) försök $attempt av $MaxAttempts$(if ($keepCode) { ' (rättar föregående försök)' })"
            $attemptStart = Get-Date
            if (-not $keepCode) { Reset-ToHead }
            Copy-Blocks $task
            $needsWork = @($task.Files | Where-Object { -not (Test-Path (Join-Path $Root $_)) -or (Test-HasTodo (Join-Path $Root $_)) }).Count -gt 0

            # --read på kommandoraden ersätter listan i .aider.conf.yml, så alla läsfiler anges här.
            $aiderArgs = @('--read', 'AGENTS.md', '--read', 'SPEC.md', '--read', '.loop/current-task.md')
            foreach ($r in $task.Reads) { $aiderArgs += @('--read', $r) }
            foreach ($f in $task.Files) { $aiderArgs += @('--file', $f) }
            if ($attempt -gt 1) { $aiderArgs += @('--read', '.loop/last-failure.txt') }
            # Nämn inga andra filnamn i meddelandet: då vill aider lägga till dem som redigerbara.
            if ($keepCode) {
                $message = "The code from the previous attempt fails. The failure details are in the read-only failure file you were given. Fix the code so the build and all tests pass. Edit only these files, using exactly these full paths: $pathList."
            } else {
                $message = "Implement the task described in the read-only task file. Follow the read-only agent rules and spec strictly. Create or edit ONLY these files, using exactly these full paths from the repository root: $pathList. Some files are pre-filled skeletons: keep the package, imports, annotations and signatures, and replace every $TodoMarker with working code. Make the build and all tests pass."
                if ($attempt -gt 1) { $message += " An earlier attempt failed. The reason is in the read-only failure file you were given: avoid the same mistake." }
            }
            if ($attempt -ge 4) { $message += " Several attempts have failed. Make the smallest possible change that makes the tests pass and keep everything that already works." }
            foreach ($g in $task.Given) { $aiderArgs += @('--read', $g) }
            $aiderArgs += @('--message', $message)

            $histStart = Get-HistoryLineCount
            if ($attempt -eq 1 -and -not $needsWork) {
                Write-Log 'Byggstenarna är kompletta, inget för modellen att fylla i. Kör bygget direkt.'
                $aiderCode = 0
            } else {
                $aiderCode = Invoke-Timed $aiderExe $aiderArgs $AiderTimeoutMinutes 'aider'
            }
            if ($aiderCode -eq -1) {
                Save-Failure "The previous attempt took too long and was stopped. Write smaller, simpler code."
                $keepCode = $false
                continue
            }

            Repair-MisplacedFiles $task
            Restore-FromHistory $task $histStart
            Clear-JavaFiles $task
            Restore-GivenTests $task
            $guardError = Test-TaskGuard $task
            if ($null -ne $guardError) {
                Write-Log "Vakten stoppade försöket: $guardError"
                if (Test-Path $VerifyLog) { Remove-Item $VerifyLog }
                Save-Failure $guardError
                $keepCode = $false
                continue
            }

            Write-Log 'Kör mvnw verify ...'
            $result = Invoke-VerifyWithInfraRetry
            for ($fix = 0; $result -eq 'fail' -and $fix -lt 3 -and (Repair-MissingImports $task); $fix++) {
                Write-Log 'Kör mvnw verify igen efter import-rättning ...'
                $result = Invoke-VerifyWithInfraRetry
            }
            if ($result -eq 'ok') {
                $ranError = Test-TestsRan $task
                if ($null -eq $ranError) { $ok = $true; break }
                Write-Log "Bygget grönt men testerna godkändes inte: $ranError"
                Save-Failure $ranError
                $keepCode = $true
                continue
            }

            Write-Log "Försök $attempt tog $(Format-Duration ((Get-Date) - $attemptStart))"
            $attemptLog = Join-Path $LoopDir "$($task.Id)-attempt$attempt-verify.log"
            if (Test-Path $VerifyLog) { Copy-Item $VerifyLog $attemptLog -Force }
            if ($result -eq 'timeout') {
                Write-Log 'Bygget tog för lång tid (kanske en test som hänger).'
                Save-Failure 'The build timed out. A test probably hangs (for example waiting on a network call without timeout). Fix it.'
            } else {
                Write-Log "Bygget rött. Detaljer i .loop\$($task.Id)-attempt$attempt-verify.log"
                Save-Failure 'The build or tests failed.'
            }
            # Första röda försöket: låt nästa försök rätta samma kod. Andra: börja om från ren start.
            $keepCode = -not $keepCode
        }

        $duration = (Get-Date) - $taskStart
        if (-not $ok) {
            Write-Help $task 'Se senaste felet nedan.'
            Save-Backup "$($task.Id)-failed"
            Reset-ToHead
            Write-Stats $task 'failed' $MaxAttempts $duration
            Write-Log "$($task.Id) misslyckades efter $MaxAttempts försök ($(Format-Duration $duration)). Stoppar. Se .loop\last-failure.txt och .loop\$($task.Id)-failed.diff"
            Send-Notify "$($task.Id) misslyckades efter $MaxAttempts försök. Loopen har stannat. Se .loop\HELP.md"
            exit 1
        }

        Set-TaskDone $task.Id
        Invoke-Git add -A
        Invoke-Git commit -q -m "$($task.Id): $($task.Title)"
        Write-Stats $task 'ok' $attempt $duration
        Write-Log "$($task.Id) klar och committad på $(Format-Duration $duration) (försök $attempt). Total tid: $(Format-Duration ((Get-Date) - $runStart))"

        if ($hasRemote -and -not $NoPush) {
            if (-not (Test-NativeQuiet { git push -q -u origin $branch })) { Write-Log 'Push misslyckades (fortsätter lokalt).' }
        }
        $done++
    }
}
finally {
    Set-KeepAwake $false
}

Write-Log "Klart för den här körningen. Tasks avklarade: $done. Total tid: $(Format-Duration ((Get-Date) - $runStart))"
