package dokumentlasaren;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.bson.BinaryVector;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;


public class DocumentImporter {

    // Gör om varje chunk till en vektor med Ollama (bge-m3)
    private final EmbeddingService embeddingService = new EmbeddingService();
    // Databasen delas med resten av appen
    private final MongoDatabase database;

    // Tar emot databasen från CliApp
    public DocumentImporter(MongoDatabase database) {
        this.database = database;
    }

    /**
     * Läser texten i en fil.
     * En .pdf öppnas med PDFBox, som plockar ut texten sida för sida.
     * Allt annat (.txt och .md) läses som vanlig text.
     * En PDF som bara innehåller bilder ger ingen text och räknas som tom.
     *
     * @param path filen som ska läsas
     * @return texten i filen
     * @throws IOException om filen inte går att läsa, t.ex. en trasig PDF
     */
    static String readText(Path path) throws IOException {
        if (path.getFileName().toString().toLowerCase().endsWith(".pdf")) {
            try (PDDocument pdf = Loader.loadPDF(path.toFile())) {
                return new PDFTextStripper().getText(pdf);
            }
        }
        return Files.readString(path);
    }

    // Importerar en fil. Anropas från CliApp.importFile(), som skickar in sökvägen
    // användaren valt (en enskild fil, eller en fil i taget från en katalog).
    public void readFile(Path path) throws IOException, NoSuchAlgorithmException {




            String content = readText(path); // .txt och .md som text, .pdf med PDFBox

            // Tomma filer (0 byte eller bara blanksteg) sparas inte (Stefans kontroll)
            if (content.isBlank()) {
                System.out.println("Filen är tom.");
                return;
            }

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            String hexHash = HexFormat.of().formatHex(hash);

            MongoCollection<Document> collection =
                    database.getCollection("bilar");

            MongoCollection<Document> chunksCollection =
                    database.getCollection("chunks");

            Document existingDocument = collection.find(
                    Filters.eq("originalPath", path.toString())
            ).first();

            // Kontrollerar om filen redan finns genom att söka på sökvägen.
            if (existingDocument != null) {

                // Hämtar filens tidigare hashvärde från databasen.
                String oldHash = existingDocument.getString("sha256");

                // Om innehållet är oförändrat behöver vi inte göra något.
                if (oldHash.equals(hexHash)) {
                    System.out.println("Filen har redan importerats och är oförändrad.");
                    return;
                }

                ObjectId documentId = existingDocument.getObjectId("_id");

                // Embeddings räknas ut först, så att inget ändras i Atlas om Ollama inte svarar.
                List<Document> chunkDocuments = createChunks(documentId, content);

                chunksCollection.deleteMany(
                        Filters.eq("documentId", documentId)
                );

                // Filen finns, men innehållet har ändrats. Uppdatera dokumentet.
                collection.updateOne(
                        Filters.eq("originalPath", path.toString()),
                        Updates.combine(
                                Updates.set("content", content),
                                Updates.set("sha256", hexHash)

                        )
                );
                chunksCollection.insertMany(chunkDocuments);

                System.out.println("Dokumentet har uppdaterats.");
                return;
            }

            // Kontrollerar om samma innehåll redan finns i databasen.
            Document duplicate = collection.find(
                    Filters.eq("sha256", hexHash)
            ).first();

            if (duplicate != null) {
                System.out.println("Samma innehåll finns redan i databasen.");
                return;
            }

            // Dokumentets id skapas här, så att chunks och embeddings kan räknas ut
            // innan något sparas. Svarar inte Ollama sparas varken dokument eller chunks.
            ObjectId documentId = new ObjectId();
            List<Document> chunkDocuments = createChunks(documentId, content);

            // Skapar ett dokument med informationen som ska sparas i databasen.
            Document document = new Document("_id", documentId)
                    .append("content", content)
                    .append("sha256", hexHash)
                    .append("originalPath", path.toString());


            //Sparat dokumentet i databasen.
            collection.insertOne(document);

            // Sparar dokumentets chunks, med en embedding var.
            chunksCollection.insertMany(chunkDocuments);


            // Söker efter det sparade dokumentet med hjälp av dess hashvärde.
            Document savedDocument = collection.find(
                    Filters.eq("sha256", hexHash)
            ).first();

            // Om dokumentet finns och jämförelsen mellan det sparade dokumentet och det "content" som lästes in från
            // filen är lika, så är det verifierat att dokumentet har sparats.
            if (savedDocument != null && savedDocument.getString("content").equals(content)) {
                System.out.println("Dokumentet har sparats och verifierats.");
            } else {
                System.out.println("Kunde inte verifiera att dokumentet sparats.");
            }



    }

    // Delar upp texten med Chunker och gör ett dokument per chunk till collection chunks,
    // med en embedding (1024 tal från bge-m3 i Ollama) som vektorindexet söker i.
    // Används både för en ny fil och för en fil vars innehåll har ändrats.
    // Kastar RuntimeException om Ollama inte svarar; då har inget sparats än.
    private List<Document> createChunks(ObjectId documentId, String content) {
        List<String> chunks = new Chunker().chunkText(content);
        List<Document> chunkDocuments = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {
            String text = chunks.get(i);

            chunkDocuments.add(new Document("documentId", documentId)
                    .append("chunkIndex", i)
                    .append("text", text)
                    .append("embedding", BinaryVector.floatVector(embeddingService.getEmbedding(text))));
        }
        return chunkDocuments;
    }
}
