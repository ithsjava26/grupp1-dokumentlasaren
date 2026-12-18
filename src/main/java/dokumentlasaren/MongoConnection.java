package dokumentlasaren;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Indexes;
import org.bson.Document;
import com.mongodb.client.model.SearchIndexModel;
import com.mongodb.client.model.SearchIndexType;
import java.util.ArrayList;
import java.util.List;

public final class  MongoConnection implements AutoCloseable {

    private static final String DATABASE_NAME = "grupparbete";
    private static final String CHUNKS_COLLECTION = "chunks";

    private final MongoClient client;
    private final MongoDatabase database;

    public MongoConnection ()  {

        String uri = System.getenv("MONGO_URI");
        if (uri == null || uri.isBlank())
            throw new IllegalStateException("MONGO_URI saknas.");

        this.client = MongoClients.create(uri);
        this.database = client.getDatabase(DATABASE_NAME);
    }

    public void createSearchIndexes() {
        //Startar funktionen för text-index i Atlas
        MongoCollection<Document> documentsCollection = this.database.getCollection("bilar");
        documentsCollection.createIndex(Indexes.compoundIndex(
                Indexes.text("originalPath"),
                Indexes.text("content")));

        //Startar vectorindex-funktionen i Atlas
        //Kontroll om indexet redan finns

        if (!this.database.listCollectionNames().into(new java.util.ArrayList<>()).contains(CHUNKS_COLLECTION))
            this.database.createCollection(CHUNKS_COLLECTION);

        MongoCollection<Document> chunksCollection = this.database.getCollection(CHUNKS_COLLECTION);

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

            Document definition = new Document("fields", List.of(vectorField));

            SearchIndexModel model = new SearchIndexModel(
                    vectorIndexName,
                    definition,
                    SearchIndexType.vectorSearch()
            );

            chunksCollection.createSearchIndexes(List.of(model));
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
