# SMHI väder-API

## URL

https://opendata-download-metfcst.smhi.se/api/category/snow1g/version/1/geotype/point/lon/18.07/lat/59.33/data.json?timeseries=12&parameters=air_temperature,symbol_code,wind_speed,wind_speed_of_gust,probability_of_precipitation,precipitation_amount_mean

API-version: snow1g version 1. Använd INTE pmp3g, den är nedlagd.
Exempelsvar: docs/smhi-example.json

## Struktur

- `timeSeries` är en lista, en post per timme.
- Varje post har `time` (ISO-sträng i UTC) och `data` (objekt med värden).
- Exempel: `json.timeSeries[0].data.air_temperature`
- Tider är i UTC. Visa i svensk tid (Europe/Stockholm).

## Fält

| Fält                         | Betydelse              | Enhet |
| ---------------------------- | ---------------------- | ----- |
| air_temperature              | Temperatur             | °C    |
| symbol_code                  | Vädersymbol, se tabell | 1–27  |
| wind_speed                   | Medelvind              | m/s   |
| wind_speed_of_gust           | Byvind                 | m/s   |
| probability_of_precipitation | Risk för nederbörd     | %     |
| precipitation_amount_mean    | Nederbörd              | mm/h  |

## symbol_code

1 Klart, 2 Lätt molnighet, 3 Halvklart, 4 Molnigt, 5 Mycket moln, 6 Mulet,
7 Dimma, 8 Lätt regnskur, 9 Regnskur, 10 Kraftig regnskur, 11 Åskskur,
12 Lätt by av regn och snö, 13 By av regn och snö, 14 Kraftig by av regn och snö,
15 Lätt snöby, 16 Snöby, 17 Kraftig snöby, 18 Lätt regn, 19 Regn,
20 Kraftigt regn, 21 Åska, 22 Lätt snöblandat regn, 23 Snöblandat regn,
24 Kraftigt snöblandat regn, 25 Lätt snöfall, 26 Snöfall, 27 Ymnigt snöfall

## Regler

- Hämta högst en gång per timme (API:t uppdateras en gång i timmen). Cacha i localStorage.
- Visa "Källa: SMHI" i widgeten (krav enligt licensen CC BY 4.0).

## Dagsprognos

- Samma URL men utan `timeseries=12` ger ca 10 dagar framåt.
- Tidsstegen är 1 timme de första dygnen, sedan glesare (flera timmar mellan posterna). Räkna därför inte med 24 poster per dag.
- Gruppera posterna per dag efter svensk tid (Europe/Stockholm), inte UTC, annars hamnar nattimmar på fel dag.
- Per dag: min och max av air_temperature.
- Vädersymbol för dagen: posten närmast kl 12:00 svensk tid den dagen.
- Visa veckodag kort på svenska (mån, tis, ons...) via toLocaleDateString('sv-SE', { weekday: 'short', timeZone: 'Europe/Stockholm' }).
