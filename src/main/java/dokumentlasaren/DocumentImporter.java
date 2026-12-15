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

        public void readFile() throws IOException, NoSuchAlgorithmException {
            try (MongoConnection mongoConnection = new MongoConnection()) {

                MongoDatabase database = mongoConnection.getDatabase();

                Path path = Path.of("testdata/test.txt");

                String content = Files.readString(path);
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
                String hexHash = HexFormat.of().formatHex(hash);


                MongoCollection<Document> collection =
                        database.getCollection("documents");

                boolean exists = collection.find(
                        Filters.eq("sha256", hexHash)
                ).first() != null;


                if (exists) {
                    System.out.println("Filen har redan importerats.");
                    return;
                }

                Document document = new Document("content", content)
                        .append("sha256", hexHash);

                collection.insertOne(document);

                System.out.println("Filen har importerats.");




            }
        }
    }



