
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

    // Importerar en fil.
    // Anropas från CliApp.importFile().
    public void readFile(Path path) throws IOException, NoSuchAlgorithmException {

        System.out.println("readFile har startat");

        try (MongoConnection mongoConnection = new MongoConnection()) {

            MongoDatabase database = mongoConnection.getDatabase();

            String content = Files.readString(path);

            // Tomma filer (0 byte eller bara blanksteg) sparas inte.
            if (content.isBlank()) {
                System.out.println("Filen är tom.");
                return;
            }

            // Beräknar ett hashvärde för filens innehåll.
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            String hexHash = HexFormat.of().formatHex(hash);

            MongoCollection<Document> collection =
                    database.getCollection("bilar");

            MongoCollection<Document> chunksCollection =
                    database.getCollection("chunks");

            // Kontrollerar om filen redan finns genom sökvägen.
            Document existingDocument = collection.find(
                    Filters.eq("originalPath", path.toString())
            ).first();

            if (existingDocument != null) {

                // Hämtar filens tidigare hashvärde.
                String oldHash = existingDocument.getString("sha256");

                // Om innehållet är oförändrat behöver vi inte göra något.
                if (oldHash.equals(hexHash)) {
                    System.out.println("Filen har redan importerats och är oförändrad.");
                    return;
                }

                ObjectId documentId = existingDocument.getObjectId("_id");

                // Tar bort de gamla chunkarna.
                chunksCollection.deleteMany(
                        Filters.eq("documentId", documentId)
                );

                // Uppdaterar originaldokumentet.
                collection.updateOne(
                        Filters.eq("originalPath", path.toString()),
                        Updates.combine(
                                Updates.set("content", content),
                                Updates.set("sha256", hexHash)
                        )
                );

                // Delar upp det nya innehållet i chunks.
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

            // Skapar originaldokumentet.
            Document document = new Document("content", content)
                    .append("sha256", hexHash)
                    .append("originalPath", path.toString());

            // Sparar dokumentet i databasen.
            collection.insertOne(document);

            // Hämtar dokumentets ID.
            ObjectId documentId = document.getObjectId("_id");

            // Delar upp innehållet i chunks.
            List<String> chunks = new Chunker().chunkText(content);

            for (int i = 0; i < chunks.size(); i++) {

                Document chunkDocument = new Document("documentId", documentId)
                        .append("chunkIndex", i)
                        .append("text", chunks.get(i));

                chunksCollection.insertOne(chunkDocument);
            }

            // Verifierar att dokumentet har sparats.
            Document savedDocument = collection.find(
                    Filters.eq("sha256", hexHash)
            ).first();

            if (savedDocument != null &&
                    savedDocument.getString("content").equals(content)) {
                System.out.println("Dokumentet har sparats och verifierats.");
            } else {
                System.out.println("Kunde inte verifiera att dokumentet sparats.");
            }
        }
    }
}
