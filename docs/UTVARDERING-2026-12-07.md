# Utvärdering: körning 2026-12-07, portfolio-api

Modell: qwen3-coder:30b via Ollama (RTX 4080 16 GB, 32 GB RAM), aider 0.86.2, 32k kontext.
Plan: 22 tasks (Spring Boot 4, hexagonal arkitektur). Modellen byggde T01–T14, Claude skrev T15–T22.

## Nyckeltal

| Mått | Värde |
|---|---|
| Tasks klara av modellen | 14 av 22 |
| Klara på första försöket | 6 av 14 (43 %): T01, T05, T08, T10, T11, T12 |
| Modelltid, lyckade tasks | ca 100 min (median ca 5 min/task) |
| Modelltid, misslyckade körningar | ca 90 min |
| Total körtid inkl. stopp och lagningar | ca 13 h (01:39–14:34), mest systemfel och väntan |
| aider-sessioner / modellanrop | 75 / 192 |
| Tokens skickade per anrop | median 13k, max 125k |
| Anrop över 32k (modellen "blind") | 15 av 192 |

## Händelser (från run.log)

| Händelse | Antal |
|---|---|
| Vakten stoppade försök | 29 (18 filer utanför tasken, 11 tomma filer) |
| Rött bygge | 28 |
| Felplacerade filer flyttade av loopen | 47 |
| Kod räddad ur aiders historik | 2 |
| Tasks som gav upp helt (stopp) | 10 |

## Felorsaker, i storleksordning

1. **Systemfel i loopen/miljön (störst tidstjuv):** trasigt testkommando i aider (PowerShell/batch och `-D`-flaggor) från T11 till T15, felaktig Docker-detektering, filer som råkade committas, aider som hänger vid avslut. Natten gick förlorad på detta.
2. **Form runt koden:** bara filnamn i stället för sökväg (47 flyttar), glömda diff-markörer, markdown i filer, kodblockets språk som filnamn.
3. **Modellen skriver fel tester:** fel förväntat värde trots facit (T06, T13), fel Spring-testuppsättning (T09), stubbar bara en av fyra frågor (T15).
4. **Modellen rättar inte enkla kompileringsfel:** saknad `import java.util.List` i flera försök.
5. **Luckor i planen:** `save` returnerade `Map.put`-värdet (T04) och gjorde T06 omöjlig.

## Vad som fungerade

- Byggstenar (skelett med signaturer och TODO): T11 1,3 min och T12 3,2 min, första försöket.
- Självläkning i loopen: flytt av filer, räddning ur historik, tvätt, import-rättning.
- Facit för testdata och färdiga tester för Spring-integration.

## Slutsats

Modellen är en bra kodskrivare för avgränsade luckor men en dålig felsökare och testförfattare.
Att bygga ett helt projekt med den var inte effektivt: det krävde mer Claude-tid för att styra och laga än att skriva koden direkt.

## Rekommendationer till nästa körning (prioriterat)

1. **Provkör miljön innan natten:** en "task 0" som kör aider + testkommando + Docker och verifierar att modellen faktiskt ser testresultat.
2. **Färdiga tester för alla tasks**, skrivna av en starkare modell. Modellen skriver bara produktionskod.
3. **Byggstenar för alla tasks** (signaturer, importer, annotationer). Modellen fyller bara metodkroppar.
4. **Mindre tasks:** en klass eller metod per task.
5. **Tidsgräns för aider 15 min** och hantering av att aider hänger vid avslut.
6. **Rätt användningsområde:** lokala modellen passar bäst för avgränsade, repetitiva uppgifter (fler endpoints, mappers, CRUD enligt mönster), inte för att bygga grunden i ett nytt projekt.

## Rådata

Loggar, `stats.csv` och aiders chatthistorik från körningen ligger inte i repot. Siffrorna ovan är hämtade ur dem.
