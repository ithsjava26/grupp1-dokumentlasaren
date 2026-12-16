package dokumentlasaren;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import org.bson.Document;
import org.bson.types.ObjectId;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;


public class DocumentImporter {

    // Importerar en fil. Anropas från CliApp.importFile(), som skickar in sökvägen
    // användaren valt (en enskild fil, eller en fil i taget från en katalog).
    public void readFile(Path path) throws IOException, NoSuchAlgorithmException {
        System.out.println("readFile har startat");

        try (MongoConnection mongoConnection = new MongoConnection()) {

            MongoDatabase database = mongoConnection.getDatabase();

            String content = Files.readString(path);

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
                List<String> chunks = new Chunker().chunkText(content);

                for (int i = 0; i < chunks.size(); i++) {

                    Document chunkDocument = new Document("documentId", documentId)
                            .append("chunkIndex", i)
                            .append("text", chunks.get(i));

                    chunksCollection.insertOne(chunkDocument);
                }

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

            // Skapar ett dokument med informationen som ska sparas i databasen.
            Document document = new Document("content", content)
                    .append("sha256", hexHash)
                    .append("originalPath", path.toString());


            //Sparat dokumentet i databasen.
            collection.insertOne(document);

            //Hämtar dokumentets id.
            ObjectId documentId = document.getObjectId("_id");

            //Anropar Chunker.
            List<String> chunks = new Chunker().chunkText(content);

            for (int i = 0; i < chunks.size(); i++) {

                Document chunkDocument = new Document("documentId", documentId)
                        .append("chunkIndex", i)
                        .append("text", chunks.get(i));

                chunksCollection.insertOne(chunkDocument);
            }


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
    }
}



