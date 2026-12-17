package dokumentlasaren;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

public final class  MongoConnection implements AutoCloseable {

    private static final String DATABASE = "grupparbete";

    private final MongoClient client;
    private final MongoDatabase database;

    public MongoConnection ()  {

        String uri = System.getenv("MONGO_URI");
        System.out.println("MongoDB-adress: " + uri);
        if (uri == null || uri.isBlank())
            throw new IllegalStateException("MONGO_URI saknas.");

        this.client = MongoClients.create(uri);
        this.database = client.getDatabase(DATABASE);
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
