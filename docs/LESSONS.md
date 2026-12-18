# LESSONS: vad qwen3-coder:30b behöver för att lyckas

Lärdomar från agentloopen (aider + Ollama, RTX 4080 16 GB, Windows). Uppdateras efter hand.

## Det modellen klarar bra
- Produktionskod för tydligt specificerade klasser: records, validering, enkla services.
- Följa ett befintligt mönster när en referensfil skickas med (`**Read:**` i planen).
- Rätta sin kod när den får en konkret felutskrift.

## Det modellen har svårt med

| Problem | Exempel | Lösning |
|---|---|---|
| Skriver bara filnamnet, inte hela sökvägen | `ProjectStatus.java` hamnade i rotmappen | Loopen flyttar filen automatiskt |
| Tar kodblockets språk som filnamn | En fil som hette `java` | Loopen gissar rätt fil via klassnamnet |
| Räknar fel när den själv hittar på testdata med flera regler | Sorteringstestet i T06 förväntade fel ordning | **Ge facit i planen:** exakt testdata och förväntat resultat |
| Missar returvärden som ingen testar | `save` returnerade `Map.put`-värdet (föregående värde) | Skriv beteendet uttryckligen i planen, t.ex. "save returns the project passed in" |
| Kontexten spricker vid långa rättningsrundor | 37k tokens > 32k, aider tappar tråden | Sammanfattad historik (6000 tokens), ny session per task |
| Glömmer regler när de inte skickas med | Gjorde fel utan AGENTS.md och SPEC.md | Skicka alltid regler och spec som skrivskyddade filer |
| Lägger till filer som nämns i meddelandet | `mvnw.cmd` blev redigerbar | Nämn aldrig andra filnamn i meddelandet |
| Glömmer `>>>>>>> REPLACE` i diff-formatet | T09: inget kunde tillämpas på tre försök | Byt till `edit-format: whole` (hela filen skrivs om) |
| Bara filnamn i `whole`-formatet gör att aider tyst slänger koden | T09 försök 2 och 3: koden fanns i svaret men inte i filen | Loopen räddar kodblocket ur `.aider.chat.history.md` |
| `whole`-formatet gav markdown-rester (```-rader, text) inne i filerna | T09: kompileringsfel på rad 2 | Tillbaka till `diff`. `whole` är sämre för qwen3-coder. Loopen tvättar dessutom Java-filer från package till sista `}` |
| Glömmer vad den själv byggt i en tidigare task | Injicerade en mapper med statiska metoder som böna | Skriv i planen hur tidigare klasser ska användas |

## Så skriver man en task som lyckas
1. **Exakta filsökvägar**, en klass per fil, få filer per task (2–4).
2. **Ett beteende per rad**, formulerat som något ett test kan kontrollera.
3. **Konkret testdata med facit** för allt som har mer än en regel (sortering, cache, gränsvärden, tid).
4. **Referensfil** under `**Read:**` när tasken liknar en tidigare.
5. **Skriv ut fällor uttryckligen** ("returnera inte resultatet av `Map.put`", "använd inte `URI.create("https://")`").
6. **Kontrollera att tidigare tasks testar det senare tasks förutsätter.** En lucka i T04 gjorde T06 omöjlig.

## Infrastruktur och miljö
- RTX 4080 och 32 GB RAM: cirka 29 tokens/s med 32k kontext. Modellen spiller delvis över i RAM.
- GPU-tunga program (även webbläsarspel) gör modellen mångdubbelt långsammare.
- Klick i PowerShell-fönstret (snabbredigering) pausar processen. Stäng av Snabbredigeringsläge.
- Ollama-appens kontextinställning och `num_ctx` i `.aider.model.settings.yml` bör vara samma (32k).
- Windows PowerShell 5.1: skicka text som UTF-8-bytes till webbtjänster, annars förstörs å, ä och ö.

## Tidsåtgång (från stats.csv)
| Task | Försök | Minuter | Notering |
|---|---|---|---|
| T01 | 1 | 3,5 | |
| T02 | 3 | 6,6 | sökvägsproblem innan självläkning |
| T03 | 2 | 7,2 | |
| T04 | 2 | 16,4 | |
| T05 | 1 | 3,7 | |
| T06 | 3+3 | 23 | lucka från T04, fel testdata |
| T07 | 2 | 4,5 | |
| T08 | 1 | 1,2 | |
| T09 | 3 | 4,1 | formatfel i diff-formatet |

Tumregel: **4–8 minuter per task när den lyckas på första försöket**, och betydligt mer när planen är otydlig.
Den största vinsten ligger i planens kvalitet, inte i fler försök.

## Slutsats efter T01–T15 (7 dec 2026)

**Modellen är en bra kodskrivare men en dålig felsökare.**
- Med en tydlig lucka att fylla (byggsten med signaturer, färdiga eller tydliga tester) går det snabbt: T11 1,3 min och T12 3,2 min, båda på första försöket.
- När den ska rätta ett fel skriver den om stora delar och upprepar samma misstag, t.ex. en saknad `import java.util.List` i tre försök, eller fel förväntat värde trots facit i testbeskrivningen (T13, 5 försök).

**Så jobbar man med den:**
1. Ge den luckor, inte uppdrag. Ju mer färdig struktur, desto bättre.
2. Låt loopen rätta mekaniska fel (importer, sökvägar, format) med regler, inte modellen.
3. Låt en starkare modell skriva testerna. Där modellen skrev egna tester gick flest försök åt.
4. Kontrollera alltid att modellen faktiskt kan köra testerna. Ett trasigt testkommando (PowerShell/batch och `-D`-flaggor) gjorde att den gissade blint från T11 till T15.
5. Lägg Maven-flaggor i `.mvn/maven.config` i stället för på kommandoraden.

| Task | Försök | Minuter | Notering |
|---|---|---|---|
| T09 | 3+3+3+3 | ~17 | Spring-testuppsättning, löst med testmall |
| T10 | 1 | 5,7 | |
| T11 | 1 | 1,3 | byggstenar |
| T12 | 1 | 3,2 | byggstenar |
| T13 | 5 | 31,4 | modellen ignorerade facit i testbeskrivningen |
| T14 | 4 | 7,3 | |
| T15 | 5 (fel) | 14,6 | testkommandot trasigt, `withFixedDelay` på fel ställe |
