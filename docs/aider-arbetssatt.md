# Interaktivt arbetssätt med aider och lokala modeller

Så jobbar jag när jag själv styr aider, en uppgift i taget. Det här kom efter agentloopen, när det blev tydligt att modellen behöver små, exakta uppgifter och någon som kontrollerar resultatet.

## Uppsättning

| Del | Val |
|---|---|
| GPU | RTX 4080 16 GB, 32 GB RAM |
| Körning | Ollama, 32k kontext (samma i Ollama-appen och `num_ctx`) |
| Verktyg | aider, `edit-format: diff` |
| Logik | `qwen3-coder:30b` |
| Markup och CSS | `gemma4:12b` |

Byt modell inne i aider:

```
/model ollama_chat/qwen3-coder:30b
/model ollama_chat/gemma4:12b
```

## Arbetsfördelning

- **En starkare modell (Claude)** gör grundarbetet: plan, underlag och det som är svårt eller säkerhetskänsligt.
- **Den lokala modellen** gör en avgränsad uppgift i taget.
- **Jag** kör aider, kontrollerar "Klart när" och committar.

Planen ska inte vara färdig kod som modellen bara kopierar. Då slösas tokens på båda sidor och modellen lär mig ingenting. Den ska beskriva vad som ska göras, så exakt att modellen kan göra det själv.

## En uppgift ser ut så här

Varje uppgift har tre delar: vilka filer, vad som ska göras, och när den är klar. Exempel ur [exempel/startsida-smhi/PLAN-weather.md](../exempel/startsida-smhi/PLAN-weather.md):

```markdown
## W6: Felhantering

Filer: weather.js

- Om fetchWeather() misslyckas eller returnerar undefined, sätt textContent i #weather till "Väder ej tillgängligt".
- Ändra ENDAST det som behövs för detta. Rör inte updateWeatherUI och inte formatet på texten som visas.
  Klart när: med en felaktig URL visas "Väder ej tillgängligt", med rätt URL ser sidan ut exakt som innan.
```

## Flödet

1. `/clear` och `/drop` så att gammal kontext försvinner.
2. `/add` bara de filer uppgiften får ändra.
3. `/read-only` för underlag: dokumentation, exempeldata, regler.
4. Klistra in uppgiften.
5. Kontrollera att aider skriver **Applied edit**. Ibland svarar modellen utan att ändra något.
6. Kontrollera "Klart när" i webbläsaren.
7. Fel: `/undo`, klistra in felet från konsolen och be modellen rätta bara det. Fastnar den två gånger tar jag det till Claude.
8. Rätt: committa och ta nästa uppgift.

## Regler som gör skillnad

- **Riktig dokumentation och exempeldata som `/read-only`.** Utan dem gissar modellen gamla API:er. I SMHI-widgeten ville den använda det nedlagda `pmp3g` i stället för `snow1g`.
- **"Behåll det som finns, lägg till, ersätt inget."** Annars skriver modellen över tidigare steg.
- **"Ändra ENDAST ..."** stoppar att uppgiften växer.
- **Begränsa filerna med `/add`**, så att modellen inte kan röra något annat.
- **Ta med felmeddelandet** när modellen ska felsöka. Utan det gissar den.
- **Ett aider-kommando per rad.**
- **En plan-fil per funktion**, så att planerna inte blandas ihop.
- **Testa modellens felsökning:** låt den försöka själv och jämför med Claudes diagnos. Det säger mycket om vad den klarar.

## Modellval i praktiken

- `gemma4:12b`: ren markup, små tydliga ändringar, CSS.
- `qwen3-coder:30b`: logik, flera filer som hänger ihop, ändringar med props och state.
- Ingen av dem: timers, state-maskiner, kantfall och långa filer. Det skrivs i förväg av en starkare modell.

## Det som inte fungerade

- **Claude Code mot Ollama** i VS Code: fungerar, men alldeles för långsamt med en 30b-modell för att vara användbart.
- **Ollama-appens chatt:** modellen ska ändra filerna själv, inte ge kod att klistra in.
- **Hela projekt i agentloopen:** se [UTVARDERING-2026-12-07.md](UTVARDERING-2026-12-07.md).
