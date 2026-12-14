package dokumentlasaren;

import com.mongodb.MongoException;
import dokumentlasaren.MongoConnection;

public class Main {
    public static void main(String[] args) {
        try (MongoConnection mongo = new MongoConnection()) {
            mongo.ping();
            System.out.println("Ansluten till Atlas, databas: " + mongo.getDatabase().getName());
        } catch (IllegalStateException e) {
            System.err.println(e.getMessage());
        } catch (MongoException e) {
            System.err.println("Kunde inte nå Atlas: " + e.getMessage());
        }
    }
}