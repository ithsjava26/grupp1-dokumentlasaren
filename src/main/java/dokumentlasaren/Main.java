package dokumentlasaren;

import com.mongodb.MongoException;

public class Main {

    public static void main(String[] args) {


        try (MongoConnection mongo = new MongoConnection()) {
            mongo.ping();
            DocumentSearch search = new DocumentSearch(mongo.getDatabase());

            search.searchDocuments("Kia");
            System.out.println("Ansluten till Atlas, databas: " + mongo.getDatabase().getName());
            new CliApp().run();
        } catch (IllegalStateException e) {
            System.err.println(e.getMessage());
        } catch (MongoException e) {
            System.err.println("Kunde inte nå Atlas: " + e.getMessage());
        }

    }
}
