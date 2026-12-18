package dokumentlasaren;

import com.mongodb.MongoException;
import redis.clients.jedis.exceptions.JedisConnectionException;

public class Main {
    public static void main(String[] args) {
        try (MongoConnection mongo = new MongoConnection();
             RedisConnection redis = new RedisConnection()) {
            mongo.ping();
            mongo.createSearchIndexes();
            System.out.println("Ansluten till Atlas, databas: " + mongo.getDatabase().getName());
            System.out.println("Ansluten till Redis: " + redis.ping());
            new CliApp(redis.getClient(), mongo.getDatabase()).start();
        } catch (IllegalStateException e) {
            System.err.println(e.getMessage());
        } catch (MongoException e) {
            System.err.println("Kunde inte nå Atlas: " + e.getMessage());
        } catch (JedisConnectionException e) {
            System.err.println("Kunde inte nå Redis: " + e.getMessage() + " Är Docker igång?");
        }
    }
}
