package dokumentlasaren;

import com.mongodb.MongoException;
import dokumentlasaren.MongoConnection;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.InvalidPathException;
import java.security.NoSuchAlgorithmException;

public class Main {
    public static void main(String[] args) throws IOException, NoSuchAlgorithmException {

        DocumentImporter importer = new DocumentImporter();
        try (MongoConnection mongo = new MongoConnection()) {
            mongo.ping();
            System.out.println("Ansluten till Atlas, databas: " + mongo.getDatabase().getName());
        } catch (IllegalStateException e) {
            System.err.println(e.getMessage());
        } catch (MongoException e) {
            System.err.println("Kunde inte nå Atlas: " + e.getMessage());
        }

       try {String path =IO.readln("Mata in sökvägen till filen: ");
           importer.readFile(Path.of(path));

       } catch (InvalidPathException e){

       }






    }


}