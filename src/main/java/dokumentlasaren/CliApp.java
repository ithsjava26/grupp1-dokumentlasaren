package dokumentlasaren;

import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import redis.clients.jedis.RedisClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.stream.Stream;

/*
 * Menyn mot användaren. CliApp svarar på frågan "vilka filer?" och
 * DocumentImporter (Stefans klass) på "vad händer med en fil?".
 *
 * Kedjan när användaren väljer 1:
 *   run() -> importPath() -> importFile(path)                   (en fil)
 *                         -> importDirectory(dir) -> importFile  (varje .txt/.md i katalogen)
 *   importFile() -> importer.readFile(file)                      (Stefans kod tar över)
 */
public class CliApp {

    // Kopplingen till Stefans kod: ett objekt av DocumentImporter som importFile() anropar
    private final DocumentImporter importer = new DocumentImporter();

    // Redis-klienten från Main, används för räknare och historik
    private final RedisClient redis;

    // Databasen i Atlas från Main, används av fulltextsökningen (menyval 2)
    private final MongoDatabase database;

    // Gör om frågan i vektorsökningen (menyval 3) till en vektor med Ollama (bge-m3)
    private final EmbeddingService embeddingService = new EmbeddingService();

    // Antal träffar och längd på utdraget som sökningarna visar
    private static final int MAX_HITS = 5;
    private static final int SNIPPET_LENGTH = 150;

    public CliApp(RedisClient redis, MongoDatabase database) {
        this.redis = redis;
        this.database = database;
    }

    // Ingången till programmet: användaren väljer läge. När ett läge avslutas
    // kommer man tillbaka hit, och "e" här avslutar hela programmet.
    public void start() {
        boolean running = true;

        do {
            printModeMenu();
            String val = IO.readln("Välj läge: ");
            if (val == null) {
                IO.println("Inmatningen tog slut, programmet avslutas");
                running = false;
                continue;
            }
            val = val.trim();

            switch (val) {
                case "1" -> runSimple();   // Demoflödet, byggs inför demon
                case "2" -> runAdvanced(); // Alla menyval vi byggt hittills
                case "e" -> {
                    IO.println("Avslutar programmet");
                    running = false;
                }
                default -> IO.println("Ogiltigt val: '" + val + "'. Välj 1, 2 eller e.");
            }
        } while (running);
    }

    // Enkelt läge: import, sökning och träffar i ett och samma flöde. Inte byggt än.
    private void runSimple() {
        IO.println("Enkelt läge är inte klart än. Välj 2 för debugläget.");
    }

    // Debugläge (avancerat): varje del har ett eget menyval. "e" går tillbaka till lägesvalet.
    private void runAdvanced() {
        boolean running = true;

        do {
            printMenu();
            String val = IO.readln("Välj menyalternativ: ");
            if (val == null) {
                return; // start() läser också null och avslutar programmet
            }
            val = val.trim(); // trim() ger en ny sträng, så resultatet måste sparas i val

            switch (val) {
                case "1" -> importPath();     // Import av fil eller katalog
                case "2" -> fullTextSearch(); // Fulltextsökning med text-indexet i Atlas
                case "3" -> vectorSearch();   // Vektorsökning med vektorindexet i Atlas
                case "4" -> showHistory();    // Historik: de senaste sökningarna (Redis)
                case "5" -> rerunSearch();    // Kör om en sökning från historiken (Redis)
                case "6" -> showStats();      // Statistik: antal sökningar (Redis)
                case "e" -> {
                    IO.println("Tillbaka till lägesvalet");
                    running = false; // Tillbaka till start()
                }
                default -> IO.println("Ogiltigt val: '" + val + "'. Välj 1-6 eller e.");
            }
        } while (running);
    }

    /**
     * Menyval 4
     * Visar de senaste sökningarna
     */
    private void showHistory() {
        List<String> historik = redis.lrange("recent:queries", 0, 9);
        if (historik.isEmpty()) {
            IO.println("Ingen historik finns ännu");
            return;
        }
        IO.println("Senaste sökningarna:");
        for (String query : historik) {
            IO.println(query);
        }
    }

    /**
     * Menyval 5
     * Visar historiken med nummer och kör om den sökning man väljer.
     */
    private void rerunSearch() {
        // Hämta de 10 senaste sökningarna, nyast först
        List<String> historik = redis.lrange("recent:queries", 0, 9);
        if (historik.isEmpty()) {
            IO.println("Ingen historik finns ännu");
            return;
        }

        // Visa listan med nummer från 1
        for (int i = 0; i < historik.size(); i++) {
            IO.println((i + 1) + ". " + historik.get(i));
        }

        // Läs in numret
        String val = IO.readln("Vilken sökning vill du köra om? ");
        if (val == null || val.isBlank()) {
            IO.println("Inget nummer angivet");
            return;
        }

        // Gör om texten till ett tal, t.ex. "2" -> 2
        int nr;
        try {
            nr = Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            IO.println("Skriv ett nummer från listan");
            return;
        }

        // Numret måste finnas i listan
        if (nr < 1 || nr > historik.size()) {
            IO.println("Välj ett nummer mellan 1 och " + historik.size());
            return;
        }

        // Listan börjar på 0, därför nr - 1
        String rad = historik.get(nr - 1);

        // Ordet före kolonet säger vilken sökning det var
        if (rad.startsWith("vektor: ")) {
            runVectorSearch(rad.substring("vektor: ".length())); // ta bort "vektor: "
        } else if (rad.startsWith("text: ")) {
            runFullTextSearch(rad.substring("text: ".length()));  // ta bort "text: "
        } else {
            runFullTextSearch(rad); // gamla rader utan typ blir fulltextsökning
        }
    }

    /**
     * Menyval 1
     * Frågar efter en sökväg och avgör om den är en fil, en katalog eller saknas.
     * Här bestäms bara vilka filer som ska importeras; själva importen sker i importFile().
     */
    private void importPath() {
        String input = IO.readln("Fil eller katalog: ");
        if (input == null || input.isBlank()) {
            IO.println("Ingen sökväg angiven");
            return;
        }

        Path path;
        try {
            path = Path.of(input.trim()); // Texten användaren skrev blir en Path som kan skickas till readFile
        } catch (InvalidPathException e) {
            IO.println("Ogiltig sökväg: " + input.trim());
            return;
        }

        if (!Files.exists(path)) {
            IO.println("Hittar inte: " + path);
        } else if (Files.isDirectory(path)) {
            importDirectory(path);
        } else if (isSupported(path)) {
            importFile(path);
        } else {
            IO.println("Stöds inte: " + path.getFileName());
        }
    }

    // Går igenom filerna direkt i katalogen (inte underkataloger) och skickar
    // varje .txt och .md till importFile(), en i taget.
    private void importDirectory(Path dir) {
        List<Path> files;
        try (Stream<Path> stream = Files.list(dir)) {
            files = stream.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            IO.println("Kunde inte läsa katalogen: " + e.getMessage());
            return;
        }

        int imported = 0;
        int unsupported = 0;
        for (Path file : files) {
            if (isSupported(file)) {
                importFile(file);
                imported++;
            } else {
                IO.println("Stöds inte: " + file.getFileName());
                unsupported++;
            }
        }
        IO.println(files.size() + " filer: " + imported + " behandlade, " + unsupported + " stöds inte");
    }

    // Här kopplas menyn ihop med Stefans kod: sökvägen skickas till readFile, som läser
    // filen, räknar SHA-256 och sparar i MongoDB.
    // readFile kastar IOException och NoSuchAlgorithmException, så de måste fångas här.
    // Ett fel i en fil skrivs ut, men stoppar inte resten av katalogen.
    private void importFile(Path file) {
        IO.print(file.getFileName() + ": ");
        try {
            importer.readFile(file); // Stefans kod tar över
        } catch (IOException e) {
            IO.println("Kunde inte läsa filen: " + e.getMessage());
        } catch (NoSuchAlgorithmException e) {
            IO.println("SHA-256 finns inte: " + e.getMessage());
        } catch (MongoException e) {
            IO.println("Kunde inte spara i Atlas: " + e.getMessage());
        } catch (RuntimeException e) {
            // EmbeddingService kastar RuntimeException när Ollama inte svarar.
            // Embeddings räknas ut innan något sparas, så filen är inte halvsparad.
            IO.println("Kunde inte skapa embeddings: " + e.getMessage() + " Är Ollama igång med bge-m3?");
        }
    }

    // Inte private, så att CliAppTest i samma paket kan testa den
    static boolean isSupported(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        return name.endsWith(".txt") || name.endsWith(".md");
    }

    /**
     * Menyval 2
     * Frågar efter ord eller en fras och skickar den vidare till runFullTextSearch.
     * En tom fråga söks inte.
     */
    private void fullTextSearch() {
        String query = IO.readln("Fråga: ");
        if (query == null || query.isBlank()) {
            IO.println("Ingen fråga angiven");
            return;
        }
        runFullTextSearch(query.strip());
    }

    /**
     * Sparar en sökning i Redis. Används av båda sökningarna.
     *
     * @param type  "text" eller "vektor", så att val 5 vet vilken sökning det var
     * @param query frågan
     */
    private void saveSearch(String type, String query) {
        redis.incr("stats:searches");                        // Val 6: räkna upp med 1
        redis.lpush("recent:queries", type + ": " + query);  // Val 4 och 5: lägg först i listan
        redis.ltrim("recent:queries", 0, 9);                 // Spara bara de 10 senaste
    }

    /**
     * Kör en fulltextsökning med en färdig fråga.
     * Anropas av menyval 2 och menyval 5 (kör om från historiken).
     * Söker med text-indexet på bilar (originalPath och content) och visar de
     * bästa träffarna först: poäng, sökväg och ett utdrag ur filen.
     *
     * @param query frågan, redan utan blanksteg i början och slutet
     */
    private void runFullTextSearch(String query) {
        saveSearch("text", query);

        MongoCollection<Document> bilar = database.getCollection("bilar");
        int rank = 0;
        try {
            // $text söker med text-indexet; textScore är hur väl dokumentet matchar
            for (Document doc : bilar.find(Filters.text(query))
                    .projection(Projections.fields(
                            Projections.include("originalPath", "path", "content"),
                            Projections.metaTextScore("score")))
                    .sort(Sorts.metaTextScore("score")) // bästa träffen först
                    .limit(MAX_HITS)) {
                rank++;
                // Dokument importerade före PR #27 har sökvägen i "path" i stället för "originalPath"
                String file = doc.getString("originalPath");
                if (file == null) {
                    file = doc.getString("path");
                }
                if (file == null) {
                    file = "(okänd fil)"; // ännu äldre dokument sparades helt utan sökväg
                }
                IO.println(String.format("%d. %s  (poäng %.2f)", rank, file, doc.getDouble("score")));
                IO.println("   " + snippet(doc.getString("content")));
            }
        } catch (MongoException e) {
            IO.println("Kunde inte söka i Atlas: " + e.getMessage());
            return;
        }

        if (rank == 0) {
            IO.println("Inga träffar för '" + query + "'");
        }
    }

    // Början av texten på en rad, högst SNIPPET_LENGTH tecken.
    // Inte private, så att CliAppTest i samma paket kan testa den
    static String snippet(String content) {
        if (content == null) {
            return "";
        }
        String oneLine = content.strip().replaceAll("\\s+", " ");
        if (oneLine.length() <= SNIPPET_LENGTH) {
            return oneLine;
        }
        return oneLine.substring(0, SNIPPET_LENGTH) + "...";
    }

    /**
     * Menyval 3
     * Frågar efter en fråga och skickar den vidare till runVectorSearch.
     * En tom fråga söks inte.
     */
    private void vectorSearch() {
        String query = IO.readln("Fråga: ");
        if (query == null || query.isBlank()) {
            IO.println("Ingen fråga angiven");
            return;
        }
        runVectorSearch(query.strip());
    }

    /**
     * Kör en vektorsökning med en färdig fråga.
     * Anropas av menyval 3 och menyval 5 (kör om från historiken).
     * Frågan blir en vektor i Ollama (bge-m3), och $vectorSearch i Atlas hittar de
     * chunks vars vektorer ligger närmast. Atlas returnerar dem redan sorterade,
     * med den mest lika först, så rank är bara ordningen i svaret.
     *
     * @param query frågan, redan utan blanksteg i början och slutet
     */
    private void runVectorSearch(String query) {
        saveSearch("vektor", query);

        List<Double> queryVector;
        try {
            queryVector = embeddingService.getEmbedding(query);
        } catch (RuntimeException e) {
            IO.println("Kunde inte nå Ollama: " + e.getMessage() + " Är Ollama igång med bge-m3?");
            return;
        }

        List<Document> pipeline = List.of(
                // Söker med vektorindexet på chunks.embedding (skapas i MongoConnection)
                new Document("$vectorSearch", new Document("index", "vector_index")
                        .append("path", "embedding")
                        .append("queryVector", queryVector)
                        .append("numCandidates", 100)
                        .append("limit", MAX_HITS)),
                // Hämtar filens sökväg från bilar, eftersom en chunk bara har documentId
                new Document("$lookup", new Document("from", "bilar")
                        .append("localField", "documentId")
                        .append("foreignField", "_id")
                        .append("as", "doc")),
                new Document("$project", new Document("_id", 0)
                        .append("chunkIndex", 1)
                        .append("text", 1)
                        .append("file", new Document("$first", "$doc.originalPath"))
                        .append("score", new Document("$meta", "vectorSearchScore"))));

        int rank = 0;
        try {
            for (Document hit : database.getCollection("chunks").aggregate(pipeline)) {
                rank++;
                String file = hit.getString("file") != null ? hit.getString("file") : "(okänd fil)";
                IO.println(String.format("%d. %s, chunk %d  (likhet %.3f)",
                        rank, file, hit.getInteger("chunkIndex", 0), hit.getDouble("score")));
                IO.println("   " + snippet(hit.getString("text")));
            }
        } catch (MongoException e) {
            IO.println("Kunde inte söka i Atlas: " + e.getMessage());
            return;
        }

        if (rank == 0) {
            IO.println("Inga träffar för '" + query + "'. Har filerna importerats med embeddings?");
        }
    }

    /**
     * Menyval 6
     * Visar antal sökningar. Läser bara räknaren, ökar den inte.
     */
    private void showStats() {
        String rakna = redis.get("stats:searches");
        if (rakna == null) {
            IO.println("Inga sökningar registrerade");
            return;
        }
        IO.println("Antal sökningar: " + rakna);
    }

    private static void printModeMenu() {
        String menyText = """
                BilDokument Inläsaren
                ====================
                1. Enkelt läge
                2. Debugläge (avancerat)
                e. Avsluta
                """;
        IO.println(menyText);
    }

    private static void printMenu() {
        String menyText = """
                Debugläge (avancerat)
                ====================
                1. Läs in fil eller katalog (.txt och .md)
                2. Fulltextsökning
                3. Vektorsökning
                4. Historik (senaste sökningar)
                5. Kör om en sökning från historiken
                6. Statistik
                e. Tillbaka
                """;
        IO.println(menyText);
    }
}
