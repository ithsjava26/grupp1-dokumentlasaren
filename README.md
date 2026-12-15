# Dokumentläsaren

En Java-CLI som läser in textdokument (`.txt` och `.md`) till MongoDB. Målet är fulltextsökning och vektorsökning i dokumenten, med Redis som cache, räknare och sökhistorik. Grupparbete 9 i kursen, grupp 1: Robban, Björn och Stefan.

## Status

| Del | Status |
| --- | --- |
| Anslutning till MongoDB Atlas | Klar |
| Meny i terminalen (`CliApp`) | Klar: import fungerar, val 2 och 3 frågar efter en sökning, val 4–6 svarar "Inte klar än" |
| Import av en fil eller en katalog | Klar |
| Dubblettkontroll med SHA-256 | Klar |
| Uppdelning av text i chunks (`Chunker`) | Påbörjad: delar texten men sparar ännu inte i MongoDB |
| Embeddings med Ollama (bge-m3) | Påbörjad: `EmbeddingService` hämtar en vektor per text men används ännu inte |
| Fulltextsökning och vektorsökning | Inte påbörjad |
| Redis: cache, räknare och historik | Inte påbörjad |

## Krav

- Java 27
- Maven 3.9
- Miljövariabeln `MONGO_URI` med adressen till Atlas-klustret
- Ollama med modellen `bge-m3` (`ollama pull bge-m3`) för embeddings
- Senare: Redis i Docker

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

Programmet ansluter till Atlas och visar en meny:

```
Ansluten till Atlas, databas: grupparbete
BilDokument Inläsaren
====================
1. Läs in fil eller katalog (.txt och .md)
2. Fulltextsökning
3. Vektorsökning
4. Historik (senaste sökningar)
5. Kör om en sökning från historiken
6. Statistik
e. Avsluta
```

Välj `1` och skriv en sökväg till en fil eller en katalog. Sökvägen räknas från projektmappen:

```
Välj menyalternativ: 1
Fil eller katalog: testdata/bilar
Stöds inte: bilregister.csv
bransletyper.md: Filen har importerats.
kia-niro.md: Filen har importerats.
...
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

En tom sökning ger "Ingen fråga angiven". Val 4–6 svarar "Inte klar än" tills Redis är byggt.

## Arkitektur

```
Main ──► CliApp ──► DocumentImporter ──► MongoDB Atlas (grupparbete.bilar)
          │
          └─ senare: Chunker ──► EmbeddingService ──► Ollama (bge-m3)
                                 └──► MongoDB (chunks)
                     sökning ──► Redis (cache, räknare, historik)
```

- **`Main`** ansluter till Atlas, kontrollerar anslutningen med en ping och startar `CliApp`.
- **`CliApp`** är menyn. Den avgör vilka filer som ska importeras: en fil, eller alla `.txt` och `.md` direkt i en katalog (inte underkataloger). Val 2 (`fullTextSearch`) och val 3 (`vectorSearch`) tar emot sökningen och anropar sökklasserna när de finns.
- **`DocumentImporter`** importerar en fil i taget: läser innehållet, räknar SHA-256 och sparar dokumentet om det inte redan finns.
- **`MongoConnection`** läser `MONGO_URI` och öppnar databasen `grupparbete`.
- **`Chunker`** delar en text i chunks. Den används ännu inte av importen.
- **`EmbeddingService`** skickar en text som JSON till Ollama (`http://localhost:11434/api/embed`, modell `bge-m3`) och returnerar vektorn som `List<Double>` med 1024 tal. Den ska användas vid import (en vektor per chunk) och vid vektorsökning (en vektor för frågan), men anropas ännu inte.

MongoDB i Atlas är den beständiga källan för dokument, chunks och vektorer, och alla i gruppen delar samma data. Redis och Ollama körs lokalt på varje dator.

## Datamodell

Databas `grupparbete`, collection `bilar`. Ett dokument per importerad fil:

```json
{
  "_id": "6b210a78949c850c07d965cb",
  "content": "# Motortyper och drivlinor\n\nDet här dokumentet förklarar ...",
  "sha256": "37d5ad7a184eb59495ec92f3289c750e632de653b9e16833c2b15b4f689cd9a5"
}
```

Planerat: metadata (`fileName`, `path`, `importedAt`) i varje dokument, och en collection `chunks` med `documentId`, `chunkIndex`, `text` och `embedding` (1024 tal från bge-m3).

## Felhantering och kantfall

| Fall | Vad programmet gör | Status |
| --- | --- | --- |
| Sökvägen finns inte | Skriver "Hittar inte: <sökväg>" | Klar |
| Ogiltig sökväg | Skriver "Ogiltig sökväg: <sökväg>" | Klar |
| Format som inte stöds (t.ex. `.csv`, `.pdf`) | Skriver "Stöds inte: <fil>" och fortsätter | Klar |
| Samma innehåll igen | Skriver "Filen har redan importerats." (samma SHA-256) | Klar |
| Fel i en fil i en katalog | Skriver felet och fortsätter med nästa fil | Klar |
| Tom fil | Sparas just nu med tomt innehåll | Kvar |
| Uppdaterad fil (samma sökväg, nytt innehåll) | Sparas som ett nytt dokument | Kvar, kräver att sökvägen sparas |
| Sökväg inom citattecken | Skriver "Ogiltig sökväg" | Kvar |

## Chunking

`Chunker` delar texten i meningar (vid `.`, `!` och `?` följt av blanksteg) och lägger 10 meningar i varje chunk. Den sista meningen i en chunk upprepas först i nästa, vilket ger 1 mening i överlapp (10 %).

Uppgiften kräver chunks på ungefär 300–500 tokens med 10–15 % överlapp. Med testmaterialet blir en chunk på 10 meningar bara cirka 160 tokens (räknat som antal ord × 1,3), eftersom meningarna är ungefär 12 ord långa. Gruppens plan är 400 tokens med 50 tokens överlapp. Storleken justeras när embeddings kommer på plats, och det verkliga antalet tokens kan kontrolleras med fältet `prompt_eval_count` i Ollamas svar.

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

kör 21 tester med JUnit 6:

- **`ChunkerTest`** (10 tester): tom text, antal chunks, överlapp, högst 10 meningar per chunk, att ingen mening försvinner och att ingen chunk bara består av överlapp.
- **`CliAppTest`** (11 tester): vilka filändelser som godkänns.

GitHub Actions (`.github/workflows/ci.yml`) kör `mvn verify` med Java 27 vid varje push till `main` och varje pull request. Importen till MongoDB testas inte där, eftersom `MONGO_URI` saknas i CI.

## Projektstruktur

```
src/main/java/dokumentlasaren/
├── Main.java               startar programmet och CliApp
├── MongoConnection.java    MONGO_URI → databasen grupparbete
├── CliApp.java             menyn, valet av filer och inmatning av sökningar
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

## Kvar att göra

- Hoppa över tomma filer och spara metadata (`fileName`, `path`, `importedAt`).
- Spara chunks i MongoDB och justera storleken till 300–500 tokens.
- Koppla ihop `Chunker` och `EmbeddingService` i importen, och skapa vektorindex i Atlas.
- Fulltextsökning och vektorsökning med tydlig utskrift av träffar, kopplade till val 2 och 3.
- Redis: cache med TTL, räknare med `INCR` och historik med `LPUSH` och `LTRIM`.
- Ta bort de gamla dokumenten i collection `documents`.
