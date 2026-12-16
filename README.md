# Dokumentläsaren

En Java-CLI som läser in textdokument (`.txt` och `.md`) till MongoDB. Målet är fulltextsökning och vektorsökning i dokumenten, med Redis som cache, räknare och sökhistorik. Grupparbete 9 i kursen, grupp 1: Robban, Björn och Stefan.

## Status

| Del | Status |
| --- | --- |
| Anslutning till MongoDB Atlas | Klar |
| Meny i terminalen (`CliApp`) | Klar: lägesval vid start (enkelt läge och debugläge), import fungerar, val 2 och 3 frågar efter en sökning, val 4 visar historiken, val 6 antalet sökningar och val 5 svarar "Inte klar än" |
| Import av en fil eller en katalog | Klar: sparar sökvägen, hoppar över tomma filer och kontrollerar att dokumentet sparats |
| Dubblettkontroll med SHA-256 | Klar |
| Uppdelning av text i chunks (`Chunker`) | Påbörjad: delar texten efter antal tecken men sparar ännu inte i MongoDB |
| Embeddings med Ollama (bge-m3) | Påbörjad: `EmbeddingService` hämtar en vektor per text men används ännu inte |
| Fulltextsökning och vektorsökning | Inte påbörjad |
| Redis: cache, räknare och historik | Påbörjad: räknar sökningar (`stats:searches`, val 6) och sparar de 10 senaste frågorna (`recent:queries`, val 4); kör om (val 5) är påbörjad och cache återstår |

## Krav

- Java 27
- Maven 3.9
- Miljövariabeln `MONGO_URI` med adressen till Atlas-klustret
- Ollama med modellen `bge-m3` (`ollama pull bge-m3`) för embeddings
- Redis i Docker på `localhost:6379`: `docker run -d --name redis -p 6379:6379 redis`

Beroenden i `pom.xml`: MongoDB-drivrutinen, Jedis (Redis), Jackson 3 (JSON mot Ollama), SLF4J och JUnit 6.

## Kom igång

### 1. Sätt `MONGO_URI`

Kör i PowerShell med ditt eget användarnamn och lösenord. Lösenordet får du privat av gruppen, aldrig via Git eller gruppchatten.

```powershell
[Environment]::SetEnvironmentVariable("MONGO_URI", "mongodb+srv://<användare>:<lösenord>@<kluster>.mongodb.net/?retryWrites=true&w=majority&appName=Cluster0", "User")
```

Starta sedan om IntelliJ så att variabeln läses in. Kontrollera i ett nytt PowerShell-fönster:

```powershell
[Environment]::GetEnvironmentVariable("MONGO_URI", "User")
```

### 2. Starta programmet

**I IntelliJ:** öppna `Main.java` och klicka på den gröna pilen bredvid `main`.

För att å, ä och ö ska fungera i sökvägar och utskrifter: **Run → Edit Configurations → Main → Modify options → Add VM options** och skriv:

```
-Dstdin.encoding=UTF-8 -Dstdout.encoding=UTF-8
```

Utan den inställningen läser Java inmatningen som Cp1252, och en sökväg som innehåller till exempel `Javakåd` hittas inte.

**I terminalen:**

```
mvn compile exec:java -Dexec.mainClass=dokumentlasaren.Main
```

## Användning

Programmet ansluter till Atlas och Redis och frågar först vilket läge som ska användas:

```
Ansluten till Atlas, databas: grupparbete
Ansluten till Redis: PONG
BilDokument Inläsaren
====================
1. Enkelt läge
2. Debugläge (avancerat)
e. Avsluta
```

Enkelt läge ska samla import, sökning och träffar i ett flöde inför demon, men är inte byggt än. Debugläget har ett menyval för varje del, och `e` går tillbaka till lägesvalet:

```
Debugläge (avancerat)
====================
1. Läs in fil eller katalog (.txt och .md)
2. Fulltextsökning
3. Vektorsökning
4. Historik (senaste sökningar)
5. Kör om en sökning från historiken
6. Statistik
e. Tillbaka
```

Välj `1` och skriv en sökväg till en fil eller en katalog. Sökvägen räknas från projektmappen:

```
Välj menyalternativ: 1
Fil eller katalog: testdata/bilar
Stöds inte: bilregister.csv
bransletyper.md: Dokumentet har sparats och verifierats.
kia-niro.md: Dokumentet har sparats och verifierats.
...
tom.txt: Filen är tom.
volvo-xc60.md: Filen har redan importerats.
12 filer: 11 behandlade, 1 stöds inte
```

Val 2 och 3 frågar efter en sökning och visar vad användaren sökte på. De kopplas till fulltextsökningen och vektorsökningen när de är byggda:

```
Välj menyalternativ: 2
Fråga: BioPower
Fulltextsökning är inte klar än: 'BioPower'

Välj menyalternativ: 3
Fråga: vilken bil kan tankas med sprit?
Vektorsökning är inte klar än: 'vilken bil kan tankas med sprit?'
```

En tom sökning ger "Ingen fråga angiven". Varje sökning som inte är tom räknas i Redis och sparas först i historiken, där de 10 senaste frågorna behålls. Val 4 visar historiken med den senaste överst, och val 6 visar antalet sökningar:

```
Välj menyalternativ: 4
Senaste sökningarna:
vilken bil kan tankas med sprit?
BioPower

Välj menyalternativ: 6
Antal sökningar: 2
```

Finns ingen historik än skriver val 4 "Ingen historik finns ännu", och val 6 skriver "Inga sökningar registrerade" om ingen har sökt. Val 5 svarar "Inte klar än".

## Arkitektur

```
Main ──► CliApp ──► DocumentImporter ──► MongoDB Atlas (grupparbete.bilar)
          │
          ├─ sökning ──► Redis (räknaren stats:searches, historiken recent:queries; senare cache)
          │
          └─ senare: Chunker ──► EmbeddingService ──► Ollama (bge-m3)
                                 └──► MongoDB (chunks)
```

- **`Main`** ansluter till Atlas och Redis, kontrollerar båda med en ping och startar `CliApp` med Redis-klienten. Båda anslutningarna stängs när programmet avslutas. Når programmet inte Atlas eller Redis skrivs ett kort felmeddelande i stället för en stacktrace.
- **`CliApp`** är menyn. Den börjar med lägesvalet (`start`), där val 1 är enkelt läge (`runSimple`) och val 2 debugläget (`runAdvanced`). Den avgör vilka filer som ska importeras: en fil, eller alla `.txt` och `.md` direkt i en katalog (inte underkataloger). Val 2 (`fullTextSearch`) och val 3 (`vectorSearch`) tar emot sökningen och anropar sökklasserna när de finns. Fulltextsökningen är delad i två: `fullTextSearch` läser och kontrollerar frågan, och `runFullTextSearch` söker med en färdig fråga, så att val 5 kan köra om en fråga från historiken utan att fråga igen. Varje sökning räknas med `INCR` på `stats:searches` och sparas med `LPUSH` och `LTRIM` i listan `recent:queries`. Val 4 (`showHistory`) läser listan med `LRANGE`, och val 6 (`showStats`) läser räknaren med `GET`.
- **`DocumentImporter`** importerar en fil i taget: läser innehållet, hoppar över tomma filer, räknar SHA-256 och sparar dokumentet med sin sökväg om det inte redan finns. Efter sparandet läses dokumentet tillbaka för att kontrollera att innehållet kom fram.
- **`MongoConnection`** läser `MONGO_URI` och öppnar databasen `grupparbete`.
- **`RedisConnection`** ansluter till Redis på `localhost:6379` med Jedis (`RedisClient`) och lämnar klienten till `CliApp`.
- **`Chunker`** delar en text i chunks på högst 1 400 tecken med 180 tecken överlapp. Den används ännu inte av importen.
- **`EmbeddingService`** skickar en text som JSON till Ollama (`http://localhost:11434/api/embed`, modell `bge-m3`) och returnerar vektorn som `List<Double>` med 1024 tal. Den ska användas vid import (en vektor per chunk) och vid vektorsökning (en vektor för frågan), men anropas ännu inte.

MongoDB i Atlas är den beständiga källan för dokument, chunks och vektorer, och alla i gruppen delar samma data. Redis och Ollama körs lokalt på varje dator.

## Datamodell

Databas `grupparbete`, collection `bilar`. Ett dokument per importerad fil:

```json
{
  "_id": "6b210a78949c850c07d965cb",
  "content": "# Motortyper och drivlinor\n\nDet här dokumentet förklarar ...",
  "sha256": "37d5ad7a184eb59495ec92f3289c750e632de653b9e16833c2b15b4f689cd9a5",
  "path": "testdata\\bilar\\motortyper.md"
}
```

`path` är sökvägen som användaren skrev. Planerat: mer metadata (`fileName`, `importedAt`) i varje dokument, och en collection `chunks` med `documentId`, `chunkIndex`, `text` och `embedding` (1024 tal från bge-m3).

I Redis (lokalt, inte delat i gruppen):

| Nyckel | Typ | Innehåll |
| --- | --- | --- |
| `stats:searches` | Sträng (tal) | Antal sökningar, ökas med `INCR` |
| `recent:queries` | Lista | De 10 senaste frågorna, den senaste först |

## Felhantering och kantfall

| Fall | Vad programmet gör | Status |
| --- | --- | --- |
| Sökvägen finns inte | Skriver "Hittar inte: <sökväg>" | Klar |
| Ogiltig sökväg | Skriver "Ogiltig sökväg: <sökväg>" | Klar |
| Format som inte stöds (t.ex. `.csv`, `.pdf`) | Skriver "Stöds inte: <fil>" och fortsätter | Klar |
| Samma innehåll igen | Skriver "Filen har redan importerats." (samma SHA-256) | Klar |
| Fel i en fil i en katalog | Skriver felet och fortsätter med nästa fil | Klar |
| Tom fil (0 byte eller bara blanksteg) | Skriver "Filen är tom." och sparar inget | Klar |
| Uppdaterad fil (samma sökväg, nytt innehåll) | Sparas som ett nytt dokument | Kvar: sökvägen sparas nu, men det gamla dokumentet ersätts inte |
| Sökväg inom citattecken | Skriver "Ogiltig sökväg" | Kvar |
| `MONGO_URI` saknas | Skriver att miljövariabeln saknas och avslutar | Klar |
| Atlas svarar inte | Skriver "Kunde inte nå Atlas: ..." och avslutar | Klar |
| Redis är inte igång | Skriver "Kunde inte nå Redis: ... Är Docker igång?" och avslutar, utan stacktrace | Klar |

## Chunking

`Chunker` delar texten i meningar (vid `.`, `!` och `?` följt av blanksteg) och fyller varje chunk med hela meningar tills nästa mening skulle göra den längre än 1 400 tecken. Nästa chunk börjar med de sista meningarna i den förra, högst 180 tecken, vilket ger cirka 13 % överlapp. En mening delas aldrig. En mening som är längre än 1 400 tecken blir en egen chunk.

Gränserna kan ändras med konstruktorn `new Chunker(maxChars, overlapChars)`. Testerna använder den med 100 och 20 tecken.

Uppgiften kräver chunks på ungefär 300–500 tokens med 10–15 % överlapp. Med testmaterialet blir det två chunks per fil. En hel chunk blir 263–295 tokens, räknat som antal ord × 1,3. Den sista chunken i en fil är kortare, 65–194 tokens. Det verkliga antalet tokens kan kontrolleras med fältet `prompt_eval_count` i Ollamas svar när embeddings kommer på plats.

## Testmaterial

`testdata/bilar/` innehåller dokument med biltema, skrivna för att testa både exakta ordträffar och sökning på betydelse:

| Fil | Innehåll |
| --- | --- |
| `volvo-xc60.md`, `volvo-v70.md` | Generationer, motorer, Bi-Fuel och Flexifuel |
| `volkswagen-golf.md` | TSI, TDI, GTI, GTE, e-Golf och dieselgate |
| `toyota-corolla.md` | Elhybrid och e-CVT |
| `tesla-model-3.md` | Elbil, versioner och laddning |
| `kia-niro.md` | Hybrid, laddhybrid och elbil i samma kaross |
| `saab-9-3.md` | Turbo, BioPower (E85) och Saabs konkurs |
| `bransletyper.md`, `motortyper.md` | Bensin, diesel, HVO100, E85, gas och el; mildhybrid, elhybrid, laddhybrid och elbil |
| `kopia-av-volvo-xc60.md` | Kantfall: samma innehåll som `volvo-xc60.md` |
| `tom.txt` | Kantfall: tom fil |
| `bilregister.csv` | Kantfall: format som inte stöds |

Exempel på frågor till demon: `search BioPower` och `search TDI` (exakta ord), `vilken bil kan tankas med sprit?` och `vilket märke fuskade med avgaserna?` (betydelse, utan samma ord som i texten).

Uppgifterna om bilarna är förenklade och skrivna som testmaterial.

## Tester och CI

```
mvn verify
```

kör 23 tester med JUnit 6:

- **`ChunkerTest`** (12 tester): tom text, en chunk för kort text, flera chunks för lång text, högst `maxChars` tecken per chunk, överlapp på högst `overlapChars` tecken, att ingen mening försvinner, att ingen chunk bara består av överlapp, att en lång mening inte delas och att ogiltiga gränser ger ett undantag.
- **`CliAppTest`** (11 tester): vilka filändelser som godkänns.

GitHub Actions (`.github/workflows/ci.yml`) kör `mvn verify` med Java 27 vid varje push till `main` och varje pull request. Importen till MongoDB testas inte där, eftersom `MONGO_URI` saknas i CI.

## Projektstruktur

```
src/main/java/dokumentlasaren/
├── Main.java               startar programmet och CliApp
├── MongoConnection.java    MONGO_URI → databasen grupparbete
├── RedisConnection.java    Redis på localhost:6379
├── CliApp.java             lägesval, menyn, valet av filer och inmatning av sökningar
├── DocumentImporter.java   läser en fil, SHA-256, sparar i bilar
├── Chunker.java            delar text i chunks
└── EmbeddingService.java   hämtar en vektor från Ollama (bge-m3)
src/test/java/dokumentlasaren/
├── ChunkerTest.java
└── CliAppTest.java
testdata/bilar/             testmaterial med biltema
.github/workflows/ci.yml    GitHub Actions
```

## Arbetssätt i Git

- En gren per del, med prefix efter typ: `feature/`, `fix/`, `test/`, `docs/`, `deps/` och `ci/`.
- All kod går till `main` via pull request som någon annan i gruppen granskar.
- Börja alltid från senaste `main`: `git switch main`, `git pull` och sedan `git switch -c <ny-gren>`.
- Lösenordet i `MONGO_URI` hamnar aldrig i koden eller på GitHub.

| PR | Innehåll | Av |
| --- | --- | --- |
| #1 | GitHub Actions CI | Robban |
| #2 | MongoDB- och Redis-beroenden | Robban |
| #3 | `MongoConnection`, `Main` och loggning | Björn |
| #4 | Läs `MONGO_URI` och skriv ut databasens namn | Robban |
| #5 | `DocumentImporter`: läsning, SHA-256 och dubblettkontroll | Stefan |
| #6 | `Chunker` | Björn |
| #7 | `CliApp` med import av fil eller katalog | Robban |
| #8 | Testmaterial med biltema och collection `bilar` | Robban |
| #9 | JUnit-tester | Robban |
| #10 | `EmbeddingService` med Ollama och Jackson 3 | Björn |
| #11 | README | Robban |
| #12 | Menyval 2 och 3 redo för sökningarna | Robban |
| #13 | README uppdaterad | Robban |
| #14 | Återställ import och start av `CliApp` efter merge direkt till `main` | Robban |
| #15 | `Chunker` efter antal tecken, och sökvägen sparas i dokumentet | Björn och Stefan |
| #16 | `ChunkerTest` för den nya `Chunker` (CI grön igen) och README | Robban |
| #17 | Lägesval vid start och anslutning till Redis | Robban |
| #18 | `CliApp` får Redis-klienten från `Main` | Robban |
| #19 | Räknaren `stats:searches` ökar vid varje sökning | Robban |
| #20 | Val 6 visar antal sökningar | Robban |
| #21 | Historik i `recent:queries`, visas i val 4 | Robban |
| #22 | Tydligt felmeddelande när Redis inte är igång | Robban |
| #23 | Fulltextsökningen delas i `fullTextSearch` och `runFullTextSearch`, förberedelse för val 5 | Robban |

Hoppet över tomma filer och felaktiga sökvägar (Stefan) gick direkt till `main` utan PR.

## Kvar att göra

- Spara mer metadata (`fileName`, `importedAt`) och ersätt dokumentet när en fil med samma sökväg får nytt innehåll.
- Spara chunks i MongoDB, och kontrollera storleken mot 300–500 tokens med `prompt_eval_count`.
- Koppla ihop `Chunker` och `EmbeddingService` i importen, och skapa vektorindex i Atlas.
- Fulltextsökning och vektorsökning med tydlig utskrift av träffar, kopplade till val 2 och 3.
- Redis: kör om en sökning från historiken (val 5) och cache av sökresultat med TTL.
- Enkelt läge: import, sökning och träffar i ett flöde inför demon.
- Ta bort de gamla dokumenten i collection `documents`.
