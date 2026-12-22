# Dokumentläsaren

En Java-CLI som läser in dokument (`.txt`, `.md` och `.pdf`) till MongoDB. Målet är fulltextsökning och vektorsökning i dokumenten, med Redis som cache, räknare och sökhistorik. Grupparbete 9 i kursen, grupp 1: Robban, Björn och Stefan.

## Status

| Del | Status |
| --- | --- |
| Anslutning till MongoDB Atlas | Klar |
| Meny i terminalen (`CliApp`) | Klar: lägesval vid start, enkelt läge som kör hela kedjan för en fråga, och debugläget med import (val 1), fulltextsökning (val 2), vektorsökning (val 3), historik (val 4), kör om en sökning (val 5) och statistik (val 6) |
| Import av en fil eller en katalog | Klar: läser `.txt`, `.md` och `.pdf` (PDFBox), sparar sökvägen, hoppar över tomma filer, uppdaterar en ändrad fil och kontrollerar att dokumentet sparats |
| Dubblettkontroll med SHA-256 | Klar |
| Uppdelning av text i chunks (`Chunker`) | Klar: varje fil delas i chunks som sparas i `chunks` |
| Embeddings med Ollama (bge-m3) | Klar: varje chunk får en vektor med 1024 tal vid import, och frågan i val 3 blir en vektor |
| Index i Atlas | Klar: text-index på `bilar` och vektorindex på `chunks`, skapas av appen vid start |
| Fulltextsökning och vektorsökning | Klar: val 2 och val 3 visar de 5 bästa träffarna med poäng |
| Redis: cache, räknare och historik | Klar: räknar sökningar och cache-träffar (val 6) från 0 vid varje start, sparar de 10 senaste frågorna (val 4), kör om en sökning (val 5) och cachar svaren från val 2 och 3 i 10 minuter; cachen töms efter en import |

## Krav

- Java 27
- Maven 3.9
- Miljövariabeln `MONGO_URI` med adressen till Atlas-klustret
- Ollama med modellen `bge-m3` (`ollama pull bge-m3`) för embeddings. Ollama måste vara igång vid import (val 1) och vektorsökning (val 3).
- Redis i Docker på `localhost:6379`: `docker run -d --name redis -p 6379:6379 redis`

Beroenden i `pom.xml`: MongoDB-drivrutinen, Jedis (Redis), Jackson 3 (JSON mot Ollama), Apache PDFBox (text ur PDF), SLF4J och JUnit 6.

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

Körkonfigurationen `Main` följer med i repot (`.run/Main.run.xml`) och har redan de VM-options som behövs för att å, ä och ö ska fungera i frågor, sökvägar och utskrifter:

```
-Dstdin.encoding=UTF-8 -Dstdout.encoding=UTF-8
```

Utan dem läser Java inmatningen som Cp1252. Då blir till exempel "sökningar" till "sÃ¶kningar" i historiken, och en sökväg som innehåller `Javakåd` hittas inte. Finns det redan en egen konfiguration som heter `Main` utan dessa VM-options: ta bort den under **Run → Edit Configurations**, så används den som följer med repot.

**I terminalen:**

```
mvn compile exec:java -Dexec.mainClass=dokumentlasaren.Main
```

## Användning

Programmet ansluter till Atlas och Redis, skapar indexen i Atlas om de saknas och frågar sedan vilket läge som ska användas:

```
Ansluten till Atlas, databas: grupparbete
Ansluten till Redis: PONG
BilDokument Inläsaren
====================
1. Enkelt läge
2. Debugläge (avancerat)
e. Avsluta
```

### Enkelt läge

Enkelt läge är byggt för demon. Appen frågar först om filer ska importeras och kör sedan hela kedjan för varje fråga: fulltextsökning, vektorsökning, historik och statistik. Det är samma som val 1, 2, 3, 4 och 6 i debugläget, men utan att användaren väljer dem en i taget:

```
Välj läge: 1
Enkelt läge
====================
Vill du importera filer först? (j/n): n

Ställ en fråga (tom rad = tillbaka): elbil från USA

== Fulltextsökning ==
1. testdata\bilar\tesla-model-3.md  (poäng 2,40)
   # Tesla Model 3 Tesla Model 3 är en elbil av sedanmodell från amerikanska Tesla. ...
2. testdata\bilar\volkswagen-golf.md  (poäng 1,70)
   # Volkswagen Golf Volkswagen Golf är en kompakt halvkombi från Tyskland. ...
...
[MISS: hämtat från Atlas, sparat i Redis i 10 min]

== Vektorsökning ==
1. testdata\bilar\tesla-model-3.md, chunk 0  (likhet 0,822)
   # Tesla Model 3 Tesla Model 3 är en elbil av sedanmodell från amerikanska Tesla. ...
2. testdata\bilar\kia-niro.md, chunk 0  (likhet 0,782)
   # Kia Niro Kia Niro är en kompakt crossover från sydkoreanska Kia. ...
...
[MISS: hämtat från Atlas, sparat i Redis i 10 min]

== Historik ==
Senaste sökningarna:
vektor: elbil från USA
text: elbil från USA

== Statistik ==
Antal frågor: 1
Cache-uppslag: 2 (fulltext och vektor räknas var för sig)
  HIT:  0
  MISS: 2

Ställ en fråga (tom rad = tillbaka):
```

Svarar man `j` visar appen först sökvägarna till testmaterialet, så att de kan kopieras och klistras in vid en demo. Sedan frågar den efter en fil eller katalog, som i val 1:

```
Vill du importera filer först? (j/n): j
Testmaterial att klistra in:
  Hela katalogen: testdata\bilar
  En fil:         testdata\bilar\volvo-v70.md
  En PDF:         testdata\bilar\volvo-240.pdf
Fil eller katalog: testdata\bilar
```

En sökväg visas bara om den finns, till exempel inte om appen startas från en annan mapp än projektmappen. Samma fråga körs med båda sökningarna, så att skillnaden syns: fulltextsökningen kräver samma ord, medan vektorsökningen hittar samma betydelse. Varje fråga räknas som en fråga, men ger två cache-uppslag och två rader i historiken. Statistiken i exemplet gäller en tom Redis. Ställs samma fråga igen svarar båda sökningarna från cachen med `[HIT …]`. En tom rad går tillbaka till lägesvalet.

### Debugläge

Debugläget har ett menyval för varje del, och `e` går tillbaka till lägesvalet:

```
Debugläge (avancerat)
====================
1. Läs in fil eller katalog (.txt, .md och .pdf)
2. Fulltextsökning
3. Vektorsökning
4. Historik (senaste sökningar)
5. Kör om en sökning från historiken
6. Statistik
e. Tillbaka
```

#### Val 1: import

Skriv en sökväg till en fil eller en katalog. Sökvägen räknas från projektmappen. Varje fil sparas i `bilar`, delas i chunks och får embeddings, så importen tar några sekunder per fil:

```
Välj menyalternativ: 1
Testmaterial att klistra in:
  Hela katalogen: testdata\bilar
  En fil:         testdata\bilar\volvo-v70.md
  En PDF:         testdata\bilar\volvo-240.pdf
Fil eller katalog: testdata/bilar
Stöds inte: bilregister.csv
bransletyper.md: Dokumentet har sparats och verifierats.
...
tom.txt: Filen är tom.
...
volvo-240.pdf: Dokumentet har sparats och verifierats.
...
volvo-xc60.md: Samma innehåll finns redan i databasen.
13 filer: 12 behandlade, 1 stöds inte
```

Importeras samma katalog igen skriver varje fil "Filen har redan importerats och är oförändrad." En fil med samma sökväg men nytt innehåll uppdateras och får nya chunks ("Dokumentet har uppdaterats.").

#### Val 2: fulltextsökning

Letar efter samma ord som i frågan, med text-indexet på `bilar`. Visar de 5 bästa filerna med poäng (`textScore`) och början av texten, den bästa först:

```
Välj menyalternativ: 2
Fråga: BioPower
1. testdata\bilar\saab-9-3.md  (poäng 0,76)
   # Saab 9-3 Saab 9-3 var en mellanklassbil från svenska Saab Automobile i Trollhättan. Den efterträdde Saab 900 och tillverkades i två generationer. Mo...
```

Finns ordet inte skrivs "Inga träffar för '<fråga>'".

#### Val 3: vektorsökning

Letar efter samma betydelse, även när frågan inte innehåller samma ord som texten. Frågan blir en vektor i Ollama, och Atlas hittar de 5 chunks vars vektorer ligger närmast. Varje träff är en chunk, så samma fil kan synas flera gånger:

```
Välj menyalternativ: 3
Fråga: elbil från USA
1. testdata\bilar\tesla-model-3.md, chunk 0  (likhet 0,807)
   # Tesla Model 3 Tesla Model 3 är en elbil av sedanmodell från amerikanska Tesla. Den visades 2016 och var tänkt att bli Teslas första elbil för en bre...
2. testdata\bilar\tesla-model-3.md, chunk 1  (likhet 0,757)
   Räckvidden beror på version, årsmodell, temperatur och körstil, och den blir kortare i kyla. ## Laddning Hemma laddas bilen oftast med laddbox över na...
3. testdata\bilar\kia-niro.md, chunk 0  (likhet 0,750)
   # Kia Niro Kia Niro är en kompakt crossover från sydkoreanska Kia. Den kom 2016 och utvecklades från början enbart för elektrifierade drivlinor. Det f...
...
```

Likheten går från 0 till 1, och högre betyder mer lik betydelse. Atlas returnerar träffarna redan sorterade.

#### Val 4, 5 och 6: historik, kör om och statistik

En tom sökning ger "Ingen fråga angiven". Varje fråga som inte är tom räknas en gång i Redis. I enkelt läge räknas en fråga också en gång, fast den körs både som fulltext och som vektor, medan HIT och MISS räknas för varje sökning. Räknarna nollställs varje gång appen startar, så val 6 visar bara den pågående körningen. Historiken och cachen ligger kvar. Varje sökning sparas först i historiken, där de 10 senaste frågorna behålls. Varje rad börjar med typen av sökning, `text:` eller `vektor:`. Val 4 visar historiken med den senaste överst, och val 6 visar antalet frågor och hur många cache-uppslag som gav HIT och MISS:

```
Välj menyalternativ: 4
Senaste sökningarna:
vektor: elbil från USA
text: BioPower

Välj menyalternativ: 6
Antal frågor: 2
Cache-uppslag: 2 (fulltext och vektor räknas var för sig)
  HIT:  0
  MISS: 2
```

Val 5 visar historiken med nummer och kör om den sökning som väljs. Typen före kolonet avgör om det blir en fulltextsökning eller en vektorsökning:

```
Välj menyalternativ: 5
1. vektor: elbil från USA
2. text: BioPower
Vilken sökning vill du köra om? 2
1. testdata\bilar\saab-9-3.md  (poäng 0,76)
   # Saab 9-3 Saab 9-3 var en mellanklassbil från svenska Saab Automobile i Trollhättan. ...
[HIT: från Redis-cache, 512 sekunder kvar]
```

Ett nummer som inte finns i listan, text eller en tom rad ger ett felmeddelande. Rader som sparades innan typen fanns körs som fulltextsökning. Finns ingen historik än skriver val 4 och 5 "Ingen historik finns ännu", och val 6 skriver "Inga sökningar registrerade" om ingen har sökt.

#### Cache: HIT och MISS

Svaren från val 2 och 3 sparas i Redis i 10 minuter. Samma fråga igen, även med andra stora och små bokstäver, svarar direkt från Redis:

```
Fråga: Volvo
1. testdata\bilar\volvo-v70.md  (poäng 1,59)
   ...
[MISS: hämtat från Atlas, sparat i Redis i 10 min]

Fråga: volvo
1. testdata\bilar\volvo-v70.md  (poäng 1,59)
   ...
[HIT: från Redis-cache, 587 sekunder kvar]
```

Vid en HIT i val 3 anropas varken Ollama eller Atlas, så en fråga som finns i cachen fungerar även när Ollama inte är igång. Efter en import (val 1) töms cachen, så att gamla svar inte visas efter ny data.

## Så hänger det ihop

```
Main ──► CliApp
           │
           ├─ val 1  import ──► DocumentImporter ──► Chunker            (delar texten)
           │                          │          └──► EmbeddingService ──► Ollama, lokalt
           │                          ▼                (en vektor per chunk)
           │                    Atlas: bilar + chunks
           │
           ├─ val 2  fulltext ──► Atlas: bilar   ($text, text-index)
           │
           ├─ val 3  vektor   ──► EmbeddingService ──► Ollama, lokalt   (frågan blir en vektor)
           │                  └─► Atlas: chunks  ($vectorSearch, vector_index) ──► bilar ($lookup)
           │
           └─ val 1–6         ──► Redis, lokalt  (cache:*, stats:*, recent:queries)
```

Bara Atlas ligger i molnet. Ollama och Redis körs lokalt, så den som importerar en fil gör det med sin egen Ollama, men alla söker sedan i samma data i Atlas.

### Import (val 1)

1. `CliApp.importPath` avgör om sökvägen är en fil eller en katalog och skickar varje `.txt`, `.md` och `.pdf` till `DocumentImporter.readFile`.
2. `readFile` läser texten med `readText`: en `.pdf` öppnas med PDFBox, som plockar ut texten, och `.txt` och `.md` läses som vanlig text. Den hoppar över en tom fil och räknar SHA-256 av innehållet.
3. Finns sökvägen redan i `bilar` (fältet `originalPath`) jämförs hashen: samma hash betyder oförändrad fil, och inget görs. Annars uppdateras dokumentet och dess gamla chunks byts mot nya.
4. Finns samma innehåll under en annan sökväg hoppas filen över som dubblett.
5. Annars delar `Chunker` texten i chunks, och `EmbeddingService` hämtar en vektor för varje chunk från Ollama.
6. Först när alla vektorer finns sparas dokumentet i `bilar` och dess chunks i `chunks`. Svarar inte Ollama sparas alltså ingenting, och filen kan importeras igen.

### Cache (val 2 och 3)

1. `saveHistory` sparar sökningen i historiken med typen först. Frågan har redan räknats av `countSearch`, en gång per fråga.
2. `printFromCache` hämtar `cache:text:<fråga>` eller `cache:vektor:<fråga>` med `GET`, med frågan i små bokstäver. Finns svaret skrivs det ut med `[HIT: …]` och sökningen avslutas.
3. Annars samlas utskriften i en `StringBuilder` medan sökningen körs, och `printAndCache` skriver ut den och sparar den med `SETEX` i 600 sekunder (`CACHE_EXPIRATION_TIME`). Redis tar bort nyckeln själv när tiden gått ut.
4. `clearCache` tar bort alla nycklar som börjar med `cache:` efter en import.

Cachen sparar den färdiga utskriften som text, så inget behöver göras om till JSON. Ett felmeddelande från Atlas eller Ollama sparas aldrig.

### Fulltextsökning (val 2)

`runFullTextSearch` kör `find` med `Filters.text(fråga)` på `bilar`. Text-indexet på `originalPath` och `content` hittar dokument som innehåller orden, och `Sorts.metaTextScore` lägger dokumentet med högst poäng först. Varje träff är en hel fil.

### Vektorsökning (val 3)

`runVectorSearch` gör om frågan till en vektor med `EmbeddingService` och kör en aggregering på `chunks`:

1. `$vectorSearch` med `vector_index` jämför frågans vektor med alla chunks och returnerar de 5 närmaste, den närmaste först.
2. `$lookup` hämtar filens `originalPath` från `bilar`, eftersom en chunk bara har `documentId`.
3. `$project` plockar ut sökväg, chunknummer, text och likheten (`vectorSearchScore`).

Varje träff är en chunk, så vektorsökningen pekar ut rätt del av en fil.

### Klasserna

- **`Main`** ansluter till Atlas och Redis, kontrollerar båda med en ping, skapar indexen med `createSearchIndexes()` och startar `CliApp` med Redis-klienten och databasen. Båda anslutningarna stängs när programmet avslutas. Når programmet inte Atlas eller Redis skrivs ett kort felmeddelande i stället för en stacktrace.
- **`CliApp`** är menyn. Den börjar med lägesvalet (`start`), där val 1 är enkelt läge (`runSimple`) och val 2 debugläget (`runAdvanced`). Enkelt läge frågar om import och skickar sedan varje fråga till `runChain`, som kör `runFullTextSearch`, `runVectorSearch`, `showHistory` och `showStats` i tur och ordning. Den avgör vilka filer som ska importeras: en fil, eller alla `.txt`, `.md` och `.pdf` direkt i en katalog (inte underkataloger). Båda sökningarna är delade i två: `fullTextSearch` och `vectorSearch` läser och kontrollerar frågan, och `runFullTextSearch` och `runVectorSearch` söker med en färdig fråga, så att val 5 (`rerunSearch`) kan köra om en fråga från historiken utan att fråga igen. `start` nollställer räknarna med `resetStats` innan lägesvalet visas. `countSearch` räknar varje fråga med `INCR` på `stats:searches`, en gång i val 2, 3 och 5 och en gång per fråga i enkelt läge. `saveHistory` sparar varje sökning med `LPUSH` och `LTRIM` i listan `recent:queries`. Val 4 (`showHistory`) läser listan med `LRANGE`, och val 6 (`showStats`) läser räknarna med `GET`: antal frågor, HIT och MISS (summan av de två visas som cache-uppslag). Cachen sköts av `printFromCache`, `printAndCache` och `clearCache` (se Cache ovan).
- **`DocumentImporter`** importerar en fil i taget enligt stegen ovan, och läser tillbaka ett nytt dokument för att kontrollera att innehållet kom fram. Den får databasen från `CliApp`, så hela importen av en katalog går över samma anslutning till Atlas som resten av appen.
- **`MongoConnection`** läser `MONGO_URI`, öppnar databasen `grupparbete` och skapar indexen i `createSearchIndexes()`: text-indexet på `bilar` och, om det saknas, vektorindexet `vector_index` på `chunks`.
- **`RedisConnection`** ansluter till Redis på `localhost:6379` med Jedis (`RedisClient`) och lämnar klienten till `CliApp`.
- **`Chunker`** delar en text i chunks på högst 1 400 tecken med 180 tecken överlapp (se Chunking).
- **`EmbeddingService`** skickar en text som JSON till Ollama (`http://localhost:11434/api/embed`, modell `bge-m3`) och returnerar vektorn som `List<Double>` med 1024 tal. Den används vid import (en vektor per chunk) och vid vektorsökning (en vektor för frågan).

## Datamodell

Databas `grupparbete` i Atlas, med två collections. Collection `bilar` har ett dokument per importerad fil:

```json
{
  "_id": "6b210a78949c850c07d965cb",
  "content": "# Motortyper och drivlinor\n\nDet här dokumentet förklarar ...",
  "sha256": "37d5ad7a184eb59495ec92f3289c750e632de653b9e16833c2b15b4f689cd9a5",
  "originalPath": "testdata\\bilar\\motortyper.md"
}
```

`originalPath` är sökvägen som användaren skrev. Collection `chunks` har ett dokument per chunk, som pekar tillbaka på filen med `documentId`:

```json
{
  "_id": "6b24f1c2...",
  "documentId": "6b210a78949c850c07d965cb",
  "chunkIndex": 1,
  "text": "## Mildhybrid En mildhybrid har ett litet elsystem ...",
  "embedding": [0.0132, -0.0481, ...]
}
```

`embedding` är 1024 tal från bge-m3. Chunks bäddas inte in i dokumentet i `bilar`, eftersom vektorindexet söker bland enskilda chunks.

| Index | Collection | Fält | Används av |
| --- | --- | --- | --- |
| `originalPath_text_content_text` (text-index) | `bilar` | `originalPath`, `content` | Val 2 |
| `vector_index` (vektorindex, 1024 dimensioner, cosinus) | `chunks` | `embedding` | Val 3 |

En collection får bara ha ett text-index. Byts fälten i text-indexet måste det gamla tas bort i Atlas (Browse Collections → `bilar` → Indexes), annars stoppar appen vid start med `IndexOptionsConflict`.

I Redis (lokalt, inte delat i gruppen):

| Nyckel | Typ | Innehåll |
| --- | --- | --- |
| `stats:searches` | Sträng (tal) | Antal frågor, ökas med `INCR` en gång per fråga, sätts till 0 när appen startar |
| `recent:queries` | Lista | De 10 senaste frågorna, den senaste först, t.ex. `text: Volvo` |
| `cache:text:<fråga>` | Sträng, TTL 600 s | Utskriften från val 2 |
| `cache:vektor:<fråga>` | Sträng, TTL 600 s | Utskriften från val 3 |
| `stats:cache:hit`, `stats:cache:miss` | Sträng (tal) | Antal svar från cachen och antal sökningar som fick köras, sätts till 0 när appen startar |

## Felhantering och kantfall

| Fall | Vad programmet gör | Status |
| --- | --- | --- |
| Sökvägen finns inte | Skriver "Hittar inte: <sökväg>" | Klar |
| Ogiltig sökväg | Skriver "Ogiltig sökväg: <sökväg>" | Klar |
| Format som inte stöds (t.ex. `.csv`, `.png`) | Skriver "Stöds inte: <fil>" och fortsätter | Klar |
| Samma fil igen, oförändrad | Skriver "Filen har redan importerats och är oförändrad." | Klar |
| Samma innehåll under en annan sökväg | Skriver "Samma innehåll finns redan i databasen." (samma SHA-256) | Klar |
| PDF utan text (bara bilder) eller trasig PDF | Utan text: "Filen är tom." Trasig: "Kunde inte läsa filen: …" | Klar |
| Fel i en fil i en katalog | Skriver felet och fortsätter med nästa fil | Klar |
| Tom fil (0 byte eller bara blanksteg) | Skriver "Filen är tom." och sparar inget | Klar |
| Uppdaterad fil (samma sökväg, nytt innehåll) | Uppdaterar dokumentet och byter dess chunks mot nya; skriver "Dokumentet har uppdaterats." | Klar |
| Ollama är inte igång vid import | Skriver "Kunde inte skapa embeddings: ... Är Ollama igång med bge-m3?" och sparar inget för filen | Klar |
| Ollama är inte igång vid vektorsökning | Skriver "Kunde inte nå Ollama: ..." | Klar |
| Sökningen ger inga träffar | Skriver "Inga träffar för '<fråga>'" | Klar |
| Ollama är inte igång, men frågan finns i cachen | Svarar från Redis med `[HIT: …]` | Klar |
| Val 5 får ett nummer som inte finns, text eller en tom rad | Skriver ett felmeddelande och går tillbaka till menyn | Klar |
| Sökväg inom citattecken | Skriver "Ogiltig sökväg" | Kvar |
| `MONGO_URI` saknas | Skriver att miljövariabeln saknas och avslutar | Klar |
| Atlas svarar inte | Skriver "Kunde inte nå Atlas: ..." och avslutar | Klar |
| Redis är inte igång | Skriver "Kunde inte nå Redis: ... Är Docker igång?" och avslutar, utan stacktrace | Klar |

## Chunking

`Chunker` delar texten i meningar (vid `.`, `!` och `?` följt av blanksteg) och fyller varje chunk med hela meningar tills nästa mening skulle göra den längre än 1 400 tecken. Nästa chunk börjar med de sista meningarna i den förra, högst 180 tecken, vilket ger cirka 13 % överlapp. En mening delas aldrig. En mening som är längre än 1 400 tecken blir en egen chunk.

Gränserna kan ändras med konstruktorn `new Chunker(maxChars, overlapChars)`. Testerna använder den med 100 och 20 tecken.

Uppgiften kräver chunks på ungefär 300–500 tokens med 10–15 % överlapp. Med testmaterialet blir det två chunks per fil. En hel chunk blir 263–295 tokens, räknat som antal ord × 1,3. Den sista chunken i en fil är kortare, 65–194 tokens. Det verkliga antalet tokens kan kontrolleras med fältet `prompt_eval_count` i Ollamas svar.

### Varför vi chunkar så här

Valet växte fram i två steg: först chunking efter antal ord, sedan efter hela meningar. Med meningar kapas ingen mening mitt i, och sammanhanget i texten följer med.

När vi testkörde mot vår databas blev chunkarna ganska små, i snitt motsvarande 130–150 tokens. Vi hade två val: öka antalet meningar per chunk och i överlappningen, eller utgå från antal tecken per chunk. Vi valde tecken, eftersom det är lättare att jämföra med ett ungefärligt antal tokens.

Nu får varje chunk vara högst 1 400 tecken och överlappningen högst 180 tecken, men båda består fortfarande av hela meningar. På så sätt:

- har varje chunk ett helt sammanhang och går att förstå när den läses för sig, vilket är det vektorsökningen jämför
- fungerar det för både långa och korta meningar
- blir chunkarna ungefär lika stora

Konstruktorn `new Chunker(maxChars, overlapChars)` gör att gränserna kan ändras om vi senare behöver ett undantag eller vill anpassa storleken. Den är också bra vid tester: med små gränser, som 100 och 20 tecken i `ChunkerTest`, räcker det med korta testtexter för att få flera chunks.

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
| `volvo-240.pdf` | PDF: kaross, säkerhet, motorer och 240 Turbo |
| `bilregister.csv` | Kantfall: format som inte stöds |

Exempel på frågor till demon: `BioPower` och `TDI` i val 2 (exakta ord), `elbil från USA` och `vilket märke fuskade med avgaserna?` i val 3 (betydelse, utan samma ord som i texten).

Katalogen importeras i bokstavsordning, så `kopia-av-volvo-xc60.md` sparas och `volvo-xc60.md` hoppas över som dubblett.

Uppgifterna om bilarna är förenklade och skrivna som testmaterial.

## Tester och CI

```
mvn verify
```

kör 32 tester med JUnit 6:

- **`ChunkerTest`** (12 tester): tom text, en chunk för kort text, flera chunks för lång text, högst `maxChars` tecken per chunk, överlapp på högst `overlapChars` tecken, att ingen mening försvinner, att ingen chunk bara består av överlapp, att en lång mening inte delas och att ogiltiga gränser ger ett undantag.
- **`CliAppTest`** (16 tester): vilka filändelser som godkänns, och utdraget som sökningarna visar.
- **`DocumentImporterTest`** (4 tester): texten ur `volvo-240.pdf` med å, ä och ö, att en `.md` läses som vanlig text, att en PDF utan text räknas som tom och att en trasig PDF ger `IOException`.

GitHub Actions (`.github/workflows/ci.yml`) kör `mvn verify` med Java 27 vid varje push till `main` och varje pull request. Importen och sökningarna testas inte där, eftersom `MONGO_URI` och Ollama saknas i CI.

## Projektstruktur

```
src/main/java/dokumentlasaren/
├── Main.java               startar programmet och CliApp
├── MongoConnection.java    MONGO_URI → databasen grupparbete, skapar indexen
├── RedisConnection.java    Redis på localhost:6379
├── CliApp.java             lägesval, menyn, valet av filer, fulltext- och vektorsökning
├── DocumentImporter.java   läser en fil (även PDF), SHA-256, sparar i bilar och chunks med embeddings
├── Chunker.java            delar text i chunks
└── EmbeddingService.java   hämtar en vektor från Ollama (bge-m3)
src/test/java/dokumentlasaren/
├── ChunkerTest.java
├── CliAppTest.java
└── DocumentImporterTest.java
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
| #24 | Vektorsökningen delas i `vectorSearch` och `runVectorSearch` | Robban |
| #27 | Chunks sparas vid import, och en ändrad fil uppdateras (`originalPath`) | Stefan |
| #28 | Text-index och vektorindex skapas när appen startar | Björn |
| #29 | `Chunker` städad | Björn |
| #30 | Text-indexet på `originalPath` | Björn |
| #31 | Val 2 söker med text-indexet | Robban |
| #32 | Val 3 söker med vektorindexet, embeddings vid import och README | Robban |
| #33 | Val 5 kör om en sökning från historiken, och README om valet av chunking | Robban |
| #34 | Cache i Redis för val 2 och 3, töms vid import, och HIT/MISS i val 6 | Robban |
| #35 | Enkelt läge: frågar om import och kör fulltext, vektor, historik och statistik för varje fråga | Robban |
| #36 | Enkelt läge visar sökvägarna till testmaterialet inför demon | Robban |
| #37 | README: PR #35 och #36 i tabellen | Robban |
| #38 | `DocumentImporter` använder appens anslutning till Atlas i stället för en ny per fil, och felsökningsutskriften är borttagen | Stefan |
| #39 | README: PR #37 och #38 i tabellen, importexemplet utan felsökningsutskrift | Robban |
| #40 | Enkelt läge räknar en fråga en gång i `stats:searches`, fast den söks både med fulltext och vektor (`countSearch` och `saveHistory`) | Robban |
| #41 | Räknarna för sökningar, HIT och MISS nollställs varje gång appen startar (`resetStats`) | Robban |
| #42 | Körkonfigurationen `.run/Main.run.xml` med UTF-8, så att å, ä och ö fungerar i IntelliJ | Robban |
| #43 | Tar bort PDF-stödet som gick direkt till `main`, så att det kan granskas i en egen PR | Robban |
| #44 | PDF-import med Apache PDFBox (`readText`), testfilen `volvo-240.pdf` och `DocumentImporterTest` | Robban |
| #45 | README: PDF i statustabellen | Robban |

Hoppet över tomma filer och felaktiga sökvägar (Stefan) gick direkt till `main` utan PR.

## Kvar att göra

- Spara mer metadata (`fileName`, `importedAt`) i varje dokument.
- Kontrollera chunkstorleken mot 300–500 tokens med `prompt_eval_count`.
- Ta bort de gamla dokumenten i collection `documents`.
