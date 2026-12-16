package dokumentlasaren;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Indexes;
import org.bson.Document;

import java.util.List;

public final class  MongoConnection implements AutoCloseable {

    private static final String DATABASE = "grupparbete";

    private final MongoClient client;
    private final MongoDatabase database;

    public MongoConnection ()  {

        String uri = System.getenv("MONGO_URI");
        if (uri == null || uri.isBlank())
            throw new IllegalStateException("MONGO_URI saknas.");

        this.client = MongoClients.create(uri);
        this.database = client.getDatabase(DATABASE);

        createSearchIndexes();
    }

    private void createSearchIndexes() {
        //Startar funktionen för text-index i Atlas
        MongoCollection<Document> documentsCollection = this.database.getCollection("bilar");
        documentsCollection.createIndex(Indexes.compoundIndex(
                Indexes.text("fileName"),
                Indexes.text("content")));

        //Startar vectorindex-funktionen i Atlas
        //Kontroll om indexet redan finns
        MongoCollection<Document> chunksCollection = this.database.getCollection("chunks");
        String vectorIndexName = "vector_index";
        boolean indexExists = false;
        for (Document index : chunksCollection.listSearchIndexes()) {
            if (vectorIndexName.equals(index.getString("name"))) {
                indexExists = true;
                break;
            }
        }
        if (!indexExists) {
            Document vectorField = new Document("type", "vector")
                    .append("path", "embedding")
                    .append("numDimensions", 1024)
                    .append("similarity", "cosine");

            Document definition = new Document("type", "vectorSearch")
            .append("fields", List.of(vectorField));

            chunksCollection.createSearchIndex(vectorIndexName, definition);
        }

    }

    public MongoDatabase getDatabase() {
        return database;
    }

    public void ping() {
        database.runCommand(new Document("ping", 1));
    }

    @Override
    public void close() {
        client.close();
    }

}
