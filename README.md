<a id="readme-top"></a>

<div align="center">

# Lokal AI-kodning

**Hur jag bygger kod med lokala modeller på mitt eget grafikkort, och vad som faktiskt fungerar**

![Ollama](https://img.shields.io/badge/Ollama-lokalt-000000?logo=ollama&logoColor=white)
![aider](https://img.shields.io/badge/aider-0.86.2-14B014)
![qwen3-coder](https://img.shields.io/badge/qwen3--coder-30b-6E40C9)
![gemma4](https://img.shields.io/badge/gemma4-12b-4285F4)
![PowerShell](https://img.shields.io/badge/PowerShell-5.1-5391FE?logo=powershell&logoColor=white)
![GPU](https://img.shields.io/badge/RTX_4080-16_GB-76B900?logo=nvidia&logoColor=white)

[Varför](#varför) · [Två arbetssätt](#två-arbetssätt) · [Resultat](#resultat) · [Lärdomar](#lärdomar) · [Innehåll](#innehåll) · [Kom igång](#kom-igång)

</div>

Det här repot samlar mina experiment med att låta lokala språkmodeller (Ollama + aider) skriva kod åt mig. Ingen molntjänst, ingen API-kostnad, bara ett RTX 4080 och mycket testande.

Den viktigaste delen är inte skripten utan **utvärderingen**: vad modellerna klarar, var de faller, och hur man måste skriva uppgifter för att de ska lyckas.

## Varför

- Spara molnkvot: låta en lokal modell göra enklare, avgränsade delar medan en starkare modell (Claude) planerar och gör det svåra.
- Lära mig prompt engineering på riktigt. En svag modell förlåter inga otydligheter, så man ser direkt vad en bra uppgift kräver.
- Se hur långt man kommer med det en vanlig speldator kan köra.

## Två arbetssätt

### 1. Agentloopen (obevakad, över natten)

`kit/run-loop.ps1` låter `qwen3-coder:30b` bygga ett Spring Boot 4-projekt task för task enligt en plan. Grundregeln är att **modellen aldrig själv får avgöra om något är klart**: skriptet bygger, kör testerna och kontrollerar resultatet.

```mermaid
flowchart LR
    P[PLAN.md<br/>nästa task] --> A[aider + qwen3-coder]
    A --> H[Självläkning<br/>sökvägar, format]
    H --> V{Vakt<br/>filer, tester}
    V -- underkänd --> A
    V -- ok --> B{mvnw verify<br/>+ ArchUnit}
    B -- rött --> A
    B -- grönt --> C[Bocka av, commit, push]
    C --> P
    A -. 5 försök slut .-> S[Stopp + HELP.md]
```

Loopen har skydd mot det mesta en svag modell hittar på: filer på fel sökväg, ändringar utanför tasken, tomma eller överhoppade tester, arkitekturbrott, hängande processer och Docker eller Ollama som försvinner. Alla skydd beskrivs i [docs/LOOP.md](docs/LOOP.md).

### 2. Interaktivt med aider (jag styr, en uppgift i taget)

Efter agentloopen gick jag över till att köra aider själv: en liten uppgift i taget med tydliga filer och ett "Klart när" som jag kontrollerar i webbläsaren. `qwen3-coder:30b` för logik, `gemma4:12b` för markup och CSS. Arbetssättet och alla regler finns i [docs/aider-arbetssatt.md](docs/aider-arbetssatt.md), med ett riktigt exempel i [exempel/startsida-smhi](exempel/startsida-smhi).

## Resultat

Första riktiga körningen (7 december 2026), ett backend-API i Spring Boot 4 med hexagonal arkitektur, 22 tasks:

| Mått | Värde |
|---|---|
| Tasks klara av modellen | 14 av 22 |
| Klara på första försöket | 6 av 14 |
| Median per lyckad task | ca 5 min |
| Filer som loopen fick flytta till rätt sökväg | 47 |
| Försök som vakten stoppade | 29 |

> [!IMPORTANT]
> Slutsatsen var att det **inte** lönade sig att bygga ett helt projekt med modellen. Det krävde mer tid från den starkare modellen att styra och laga än att skriva koden direkt. Resten (T15–T22) skrevs av Claude.

Hela utvärderingen, med felorsaker och rekommendationer: [docs/UTVARDERING-2026-12-07.md](docs/UTVARDERING-2026-12-07.md). Projektet som byggdes: [nollable/kson-portfolio-api](https://github.com/nollable/kson-portfolio-api).

## Lärdomar

Kort version. Den långa finns i [docs/LESSONS.md](docs/LESSONS.md).

- **Bra kodskrivare, dålig felsökare.** Modellen fyller i en tydlig lucka snabbt, men när den ska rätta ett fel skriver den om för mycket och upprepar misstaget.
- **Ge luckor, inte uppdrag.** Skelett med signaturer och `TODO(loop)` gick på 1–3 minuter, första försöket.
- **Låt en starkare modell skriva testerna.** Där modellen skrev egna tester gick flest försök åt.
- **Formen fallerar oftare än logiken:** bara filnamn i stället för sökväg, glömda diff-markörer, markdown-rester i koden. Det löses bäst med regler i loopen, inte med fler försök.
- **Ge facit för testdata.** Modellen räknar fel när den själv hittar på data med flera regler.
- **Ge riktig dokumentation som skrivskyddad fil.** Annars gissar den gamla API:er (SMHI:s nedlagda `pmp3g` i stället för `snow1g`).
- **Provkör miljön först.** En natt gick förlorad på ett trasigt testkommando som gjorde att modellen gissade blint.
- **Rätt användning:** avgränsade, repetitiva uppgifter enligt ett befintligt mönster. Inte grunden i ett nytt projekt.

## Innehåll

```
docs/
  LOOP.md                     hur agentloopen fungerar och alla skydd
  LESSONS.md                  vad qwen3-coder behöver för att lyckas
  UTVARDERING-2026-12-07.md   nyckeltal och felorsaker från första körningen
  aider-arbetssatt.md         interaktivt arbetssätt, modellval, regler
kit/                          agentloopen som den kördes mot portfolio-api
  run-loop.ps1                loopen
  setup.ps1                   skapar projektet från start.spring.io
  AGENTS.md, SPEC.md, PLAN.md regler, spec och 22 tasks
  blocks/                     byggstenar och givna tester (från T11)
  skeleton/                   ArchUnit-test, application.yaml, maven.config
exempel/startsida-smhi/       plan och API-underlag för en väderwidget
```

## Kom igång

> [!NOTE]
> Kitet är skrivet för ett specifikt projekt (portfolio-api) och för Windows. Se det som ett fungerande exempel att utgå från, inte som ett färdigt verktyg.

Krav: Windows, Ollama med `qwen3-coder:30b` och 32k kontext, aider, Docker Desktop, Java 25 och git. Steg för steg i [kit/SETUP.md](kit/SETUP.md).

```powershell
ollama pull qwen3-coder:30b
pip install aider-chat
powershell -ExecutionPolicy Bypass -File .\kit\setup.ps1 -Target C:\dev\mitt-projekt
cd C:\dev\mitt-projekt
powershell -ExecutionPolicy Bypass -File .\run-loop.ps1 -MaxTasks 1 -NoPush
```

<div align="right"><a href="#readme-top">Till toppen</a></div>
