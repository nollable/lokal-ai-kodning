# Plan: SMHI-väderwidget

Underlag: docs/smhi.md och docs/smhi-example.json (läs, ändra inte).
Ren JavaScript, inga ramverk, inga nya beroenden.
Gäller alla steg: behåll allt som redan visas i #weather. Lägg till, ersätt inget.

## Klart

- W1: Hämta data
- W2: Aktuell temperatur
- W3: Vädertext och vind
- W4: Kommande timmar
- W5: Cache
- Fix: return utanför funktion, återställt temperatur/vädertext/vind

## W6: Felhantering

Filer: weather.js

- Om fetchWeather() misslyckas eller returnerar undefined, sätt textContent i #weather till "Väder ej tillgängligt".
- Ändra ENDAST det som behövs för detta. Rör inte updateWeatherUI och inte formatet på texten som visas.
  Klart när: med en felaktig URL visas "Väder ej tillgängligt", med rätt URL ser sidan ut exakt som innan.

## W7: Struktur i widgeten

Filer: weather.js

- Skriv om slutet av updateWeatherUI så att den bygger element i stället för en textsträng med \n:
  - <div class="weather-now"> med temperaturen följt av "°" (t.ex. "1°")
  - <div class="weather-desc"> med vädertext och vind, t.ex. "Klart, 5.2 m/s". Visa INTE symbol_code-siffran.
  - <div class="weather-hours"> med en <div class="weather-hour"> per timme, som innehåller klockslag, temperatur med "°" och nederbördsrisk i %
  - <div class="weather-source"> med texten "Källa: SMHI"
- Töm #weather innan elementen läggs till. Använd textContent, inte innerHTML.
- Ändra inget annat i weather.js.
  Klart när: samma data syns som innan, men uppdelad på rader.

## W8: Styling

Filer: style.css

- Lägg till regler för #weather, .weather-now, .weather-desc, .weather-hours, .weather-hour och .weather-source. Ändra inga befintliga regler.
- #weather: position: fixed; top: 20px; right: 20px; bakgrund var(--surface), border 1px solid var(--glass-border), border-radius var(--radius), padding 16px.
- .weather-now: stor text (ca 2.5rem), fetstil.
- .weather-desc: var(--muted), ca 0.9rem.
- .weather-hours: display flex, gap 12px, margin-top 12px. .weather-hour: text-align center, ca 0.8rem.
- .weather-source: var(--muted), ca 0.7rem, margin-top 8px.
  Klart när: widgeten syns uppe till höger och resten av sidan ser ut exakt som innan.

## W9: Hämta hela prognosen

Filer: weather.js

- Ta bort `timeseries=12` från URL:en. Behåll parameters.
- Timmarna som redan visas ska fortfarande vara de 6 första posterna.
- Behåll allt annat som det är.
  Klart när: widgeten ser ut exakt som innan och konsolen visar fler än 12 poster.

## W10: Räkna ut dagsprognos

Filer: weather.js

- Lägg till en funktion getDailyForecast(timeSeries) enligt "Dagsprognos" i docs/smhi.md.
- Den returnerar en lista med objekt: { day: "tis", min: -3, max: 1, symbol: 1 } för de 5 kommande dagarna, med idag först.
- Logga resultatet med console.log. Visa inget nytt på sidan än.
  Klart när: konsolen visar 5 dagar med rimliga min/max.

## W11: Visa dagsprognos

Filer: weather.js

- Under timmarna, lägg till <div class="weather-days"> med en <div class="weather-day"> per dag: veckodag, vädertext från SYMBOLS, min° och max°.
- Behåll allt som redan visas. Lägg till, ersätt inget.
  Klart när: 5 dagar syns under timmarna.

## W12: Styla dagsprognos

Filer: style.css

- Lägg till regler för .weather-days och .weather-day. Ändra inga befintliga regler.
- .weather-days: margin-top 12px, border-top 1px solid var(--glass-border), padding-top 8px.
- .weather-day: display flex, justify-content space-between, gap 12px, ca 0.85rem. Min-temperaturen i var(--muted).
  Klart när: dagarna ligger snyggt under timmarna och resten ser ut som innan.
