# LOOP: hur agentloopen fungerar och vilka skydd den har

`run-loop.ps1` låter en lokal modell (qwen3-coder:30b via Ollama och aider) bygga projektet task för task enligt `PLAN.md`.
Grundprincipen: **modellen får aldrig själv avgöra om något är klart.** Skriptet kontrollerar allt med körbara kontroller.

## Flödet för en task

1. Tar första `### [ ]` i PLAN.md och skriver ut den till `.loop\current-task.md`.
2. Startar aider med reglerna (AGENTS.md), specen (SPEC.md), tasken och taskens filer.
3. **Självläkning:** flyttar filer som hamnat på fel sökväg.
4. **Vakten:** kontrollerar filer och antal tester innan bygget.
5. **Bygget:** `mvnw.cmd -B verify` (kompilering, alla tester, ArchUnit).
6. **Testkontroll:** säkerställer att taskens testklasser faktiskt kördes.
7. Allt grönt: bockar av i PLAN.md, committar och pushar till arbetsbranchen.
8. Annars nytt försök, högst 5 per task (`-MaxAttempts`).

## Försöksstrategi

| Försök | Vad som händer |
|---|---|
| 1 | Skriver koden från ren start |
| 2 | Om försök 1 gav rött bygge: **rättar samma kod** med felutskriften (det mesta brukar redan vara rätt) |
| 3 | Börjar om från ren start, med vetskap om vad som gick fel |
| 4–5 | Växlar på samma sätt, och modellen ombeds göra minsta möjliga ändring |

Om vakten stoppar ett försök börjar nästa alltid från ren start.
När alla försök är slut stannar loopen och skriver `.loop\HELP.md`, eftersom senare tasks bygger på tidigare.

## Skydd och självläkning, ett i taget

### Felplacerade filer
**Problem:** Qwen skriver ofta bara `ProjectStatus.java` i stället för hela sökvägen, så aider skapar filen i rotmappen.
**Skydd:** efter varje aider-körning flyttas sådana filer till sökvägen som tasken anger.
Dessutom tas alla `.java`/`.sql`-filer i rotmappen bort ur git vid start och före varje task, om de skulle ha råkat committas.
Flyttade filer plockas också bort ur gits staging-yta (aider lägger dit nya filer direkt). Skriver modellen ett filnamn som inte matchar
något, t.ex. `java` från kodblockets språk, gissar loopen rätt fil via klassnamnet i innehållet. Går det inte tas skräpfilen bort.

### Smutsig arbetsyta
**Problem:** Ctrl+C, krasch eller ett stopp mitt i en task lämnar halvfärdiga filer. Aider lägger dessutom nya filer i gits staging-yta,
så de kan följa med i en commit du gör för hand.
**Skydd:** vid start sparas alla ocommittade ändringar som en diff i `.loop\backup-<tid>.diff` och arbetsytan städas automatiskt.
När en task misslyckas helt sparas försöket i `.loop\<task>-failed.diff` och arbetsytan städas. Ingenting går förlorat.

### Filer utanför tasken
**Problem:** modellen kan ändra `pom.xml`, gamla tester eller andra filer.
**Skydd:** vakten underkänner försöket om någon fil utanför taskens lista ändrats.

### Fusk med tester
**Problem:** en svag modell kan få bygget grönt genom att skriva tomma eller för få tester, eller hoppa över dem.
**Skydd:**
- varje fil i tasken måste finnas och inte vara tom
- `@Disabled` är förbjudet
- antalet `@Test` måste vara minst lika många som beteenden i tasken
- efter grönt bygge kontrolleras Surefire-rapporterna: varje testklass ska ha körts, med minst ett test och inga överhoppade

### Arkitekturbrott
**Problem:** modellen lägger Spring i domänen eller låter adaptrar prata direkt med varandra.
**Skydd:** `ArchitectureTest` (ArchUnit) körs i varje bygge och går rött vid brott.

### Hängande processer
**Problem:** aider eller ett test kan hänga för evigt (t.ex. ett nätverksanrop utan timeout).
**Skydd:** tidsgräns på aider (30 min) och Maven-bygget (15 min). Processen och dess barnprocesser avbryts och försöket räknas som misslyckat.

### Docker eller Ollama försvinner
**Problem:** Docker Desktop startar om eller Ollama kraschar. Då fallerar bygget fast koden är rätt.
**Skydd:** före varje försök kontrolleras båda. Saknas någon väntar loopen upp till 15 min.
Om bygget fallerar med Docker-fel körs det om efter att Docker kommit tillbaka, utan att räknas som modellens fel.

### Datorn somnar
**Skydd:** skriptet säger åt Windows att inte gå i viloläge medan det kör. Skärmen får släckas. Inställningen släpps när skriptet avslutas.
`powercfg` behövs alltså inte längre.

### För stor kontext
**Problem:** när chatten växer över 32k tokens tappar modellen tråden.
**Skydd:** aider sammanfattar chatthistoriken (tak 6000 tokens), och varje task startar en ny aider-session.

### Aider lägger till fel filer
**Problem:** nämns ett filnamn i meddelandet vill aider lägga till filen som redigerbar.
**Skydd:** meddelandet nämner bara taskens egna filer. Regler, spec och felbeskrivning skickas som skrivskyddade filer.

## Loggar och statistik (`.loop\`)

| Fil | Innehåll |
|---|---|
| `run.log` | Allt loopen gjort, med tidsstämplar |
| `stats.csv` | En rad per task: resultat, antal försök, minuter. Öppnas i Excel |
| `current-task.md` | Tasken som körs just nu |
| `last-failure.txt` | Det modellen fick veta om senaste felet |
| `verify.log` | Senaste Maven-körningen |
| `T05-attempt1-verify.log` | Maven-logg per misslyckat försök |
| `T05-failed.diff`, `backup-*.diff` | Sparade ändringar från stopp och städning |

## Notiser till mobilen (valfritt)

1. Installera appen **ntfy** och prenumerera på ett eget, svårgissat ämne, t.ex. `<eget-svårgissat-ämne>`.
2. Starta loopen med `-NtfyTopic <eget-svårgissat-ämne>`.

Du får notis när en task misslyckas, när Docker/Ollama försvinner och när allt är klart.
Ämnet är publikt för den som känner till namnet, så skicka inget känsligt (det gör loopen inte).

## Parametrar

| Parameter | Standard | Betydelse |
|---|---|---|
| `-MaxTasks` | 100 | Max antal tasks den här körningen |
| `-MaxAttempts` | 5 | Försök per task |
| `-AiderTimeoutMinutes` | 30 | Tidsgräns per aider-körning |
| `-VerifyTimeoutMinutes` | 15 | Tidsgräns per Maven-bygge |
| `-InfraWaitMinutes` | 15 | Hur länge den väntar på Docker/Ollama |
| `-NtfyTopic` | (av) | Ämne för pushnotiser |
| `-NoPush` | av | Pusha inte till GitHub |

## Det loopen inte kan lösa

- **Otydliga tasks.** Fastnar samma task gång på gång är det oftast beskrivningen i PLAN.md som behöver bli tydligare.
- **Fel i specen.** Om SPEC.md beskriver något som inte fungerar i Spring Boot 4 hjälper inga försök.
- **Grafikkortet delas.** Spel eller annat GPU-tungt gör modellen mycket långsammare.
