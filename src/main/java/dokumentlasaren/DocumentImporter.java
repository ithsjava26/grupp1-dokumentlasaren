package dokumentlasaren;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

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

                boolean exists = collection.find(
                        Filters.eq("sha256", hexHash)
                ).first() != null;

                               if (exists) {
                    System.out.println("Filen har redan importerats.");
                    return;
                }

                Document document = new Document("content", content)
                        .append("sha256", hexHash).append("" +
                                "path", path.toString());

                collection.insertOne(document);
                Document savedDocument = collection.find(
                        Filters.eq("sha256", hexHash)
                ).first();



                if (savedDocument != null && savedDocument.getString("content").equals(content)) {
                    System.out.println("Dokumentet har sparats och verifierats.");
                } else {
                    System.out.println("Kunde inte verifiera att dokumentet sparats.");
                }


            }
        }
    }



