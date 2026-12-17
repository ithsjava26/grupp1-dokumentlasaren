package dokumentlasaren;

import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import org.bson.conversions.Bson;


public class DocumentSearch {
    private MongoDatabase database;

    public DocumentSearch(MongoDatabase database) {
        this.database = database;
    }

    public void searchDocuments(String searchText) {


       MongoCollection<Document> collection = database.getCollection("bilar");

        Bson filter = Filters.regex("content", searchText, "i");

        FindIterable<Document> results = collection.find(filter);

       for(Document document: results){
           IO.println(document.getString("content").replace(". ", ".\n"));
        }

    }
    }

