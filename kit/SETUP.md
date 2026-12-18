# SETUP: portfolio-api med lokal agentloop

Allt körs lokalt: Ollama + qwen3-coder:30b + aider. Ingen Claude-usage.

## Vad som finns i paketet

| Fil | Var den ska ligga | Vad den gör |
|---|---|---|
| `AGENTS.md` | repots rot | Regler som agenten alltid läser |
| `SPEC.md` | repots rot | Exakt vad som ska byggas |
| `PLAN.md` | repots rot | 22 tasks i ordning, med filer och testbeteenden |
| `run-loop.ps1` | repots rot | Loopen: task, test, vakt, commit, push |
| `.aider.conf.yml` | repots rot | aider-inställningar (modell, diff-format, auto-test) |
| `.aider.model.settings.yml` | repots rot | 32k kontext för modellen |
| `skeleton/...` | samma sökväg i projektet | ArchUnit-test, application.yaml |
| `ci.yml` | `.github/workflows/ci.yml` | GitHub Actions (setup.ps1 lägger den rätt) |
| `setup.ps1` | körs från paketmappen | Skapar hela grunden automatiskt |

## 0. Förberedelser

1. Starta om datorn.
2. Starta Docker Desktop och Ollama.
3. I Ollama: **Cloud av**, **Context length 32k**.
4. Kontrollera att modellen finns: `ollama list` ska visa `qwen3-coder:30b`.

## 1. Java 25 (om du inte redan har det)

```powershell
winget install EclipseAdoptium.Temurin.25.JDK
```
Öppna en ny terminal. `java -version` ska visa 25.

## 2. Kör setup-skriptet

```powershell
powershell -ExecutionPolicy Bypass -File <sökväg-till-kit>\setup.ps1
```
Skriptet gör allt detta åt dig:
- kontrollerar Java 25, JAVA_HOME, Docker och git
- hämtar projektet från start.spring.io (senaste stabila Spring Boot 4.x, rätt beroenden)
- skapar `C:\dev\kson-portfolio-api` och kopierar in agentfilerna och skelettet
- lägger till ArchUnit och WireMock i `pom.xml`, `@ConfigurationPropertiesScan` i huvudklassen och `public` på TestcontainersConfiguration
- kör `mvnw verify` (första gången tar det några minuter)
- skapar git-repo med `main` och arbetsbranchen `agent/v1`
- skapar ett privat GitHub-repo om du har `gh` inloggat

Stoppar den med ett fel: klistra in det i chatten.

## 3. GitHub (om skriptet inte gjorde det)

Skapa ett **privat** repo på github.com, `kson-portfolio-api`, utan README. Sedan i `C:\dev\kson-portfolio-api`:
```powershell
git remote add origin https://github.com/<ditt-konto>/kson-portfolio-api.git
git push -u origin main
git push -u origin agent/v1
```
På GitHub: Settings > Branches > Add rule för `main`: kräv pull request och att checken `verify` är grön.

## 4. Pilotkörning (sitt bredvid)

```powershell
cd C:\dev\kson-portfolio-api
powershell -ExecutionPolicy Bypass -File .\run-loop.ps1 -MaxTasks 1 -NoPush
```
Titta sedan på resultatet: `git show --stat` och läs koden. Ser det bra ut:
```powershell
powershell -ExecutionPolicy Bypass -File .\run-loop.ps1 -MaxTasks 3
```
Fungerar även det: kör utan `-MaxTasks` och låt den gå.

## 5. Under körningen

- **Rör inte repot** medan loopen kör (den återställer ocommittade ändringar vid fel).
- **Pausa:** `New-Item PAUSE` i repomappen. Loopen stannar när pågående task är klar.
- **Fortsätt:** `Remove-Item PAUSE` och starta skriptet igen.
- **Ctrl+C:** vid nästa start frågar skriptet om det ska återställa till senaste gröna commit. Svara `j`.
- **Loggar:** `.loop\run.log` (vad loopen gjort), `.loop\verify.log` (senaste Maven-körning), `.loop\last-failure.txt` (vad agenten fick veta om felet).

## 6. Om en task fastnar

Loopen stoppar efter 3 misslyckade försök. Då kan du:
1. Köra skriptet igen. Det börjar om samma task från ren start.
2. Förtydliga tasken i `PLAN.md` (oftast det som hjälper), committa och kör igen.
3. Lösa den själv, committa och ändra `### [ ]` till `### [x]` för tasken.

Mest sannolika problemtasks: **T07** (Postgres-array i Hibernate), **T09, T16, T21, T22** (Spring-kontext), **T14, T15** (WireMock).

## 7. När allt är klart

Skapa en pull request `agent/v1` till `main` på GitHub, vänta på grön CI, granska och merga.
