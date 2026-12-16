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

<<<<<<< Updated upstream
        public void readFile() throws IOException, NoSuchAlgorithmException {
=======
    String originalPath;

        // Importerar en fil. Anropas från CliApp.importFile(), som skickar in sökvägen
        // användaren valt (en enskild fil, eller en fil i taget från en katalog).
        public void readFile(Path path) throws IOException, NoSuchAlgorithmException {
>>>>>>> Stashed changes
            try (MongoConnection mongoConnection = new MongoConnection()) {

                MongoDatabase database = mongoConnection.getDatabase();

                Path path = Path.of("testdata/test.txt");

                String content = Files.readString(path);
<<<<<<< Updated upstream
=======

                // Tomma filer (0 byte eller bara blanksteg) sparas inte (Stefans kontroll)
                if (content.isBlank()) {
                    System.out.println("Filen är tom.");
                    return;
                }

                if (path.toString() == ) {

                }

>>>>>>> Stashed changes
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
                String hexHash = HexFormat.of().formatHex(hash);


                MongoCollection<Document> collection =
                        database.getCollection("bilar");



                boolean exists = collection.find(
                        Filters.eq("sha256", hexHash)
                ).first() != null;

<<<<<<< Updated upstream

                if (exists) {
=======
                //Om filen finns och originalPath är samma som path ska

                               if (exists || path.equals(originalPath) ) {
>>>>>>> Stashed changes
                    System.out.println("Filen har redan importerats.");
                    return;
                }

                Document document = new Document("content", content)
<<<<<<< Updated upstream
                        .append("sha256", hexHash);
=======
                        .append("sha256", hexHash).append("" +
                                "originalPath", path.toString());
>>>>>>> Stashed changes

                collection.insertOne(document);

                System.out.println("Filen har importerats.");




            }
        }
    }



