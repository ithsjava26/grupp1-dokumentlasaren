package dokumentlasaren;

import com.mongodb.client.MongoClient;

public final class MongoConnection {
    public MongoConnection() {
        String uri = System.getenv("MONGODB_URI");
        if (uri == null || uri.isBlank())
            throw new IllegalStateException("MONGO_URI saknas.");
    }

}
