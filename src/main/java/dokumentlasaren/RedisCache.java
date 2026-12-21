package dokumentlasaren;

import redis.clients.jedis.RedisClient;

import java.util.Set;

/*
 * Cachen för sökresultat i Redis. Klassen pratar bara med Redis och skriver
 * aldrig ut något: utskrifterna sköter CliApp.
 *
 * Kedjan vid en sökning (val 2, 3 och 5, och varje fråga i enkelt läge):
 *   CliApp -> cache.get(key)        HIT: svaret finns, skrivs ut direkt
 *                                   MISS: null, SearchService söker i Atlas
 *   CliApp -> cache.put(key, svar)  sparas i 10 minuter
 *
 * Efter en import tömmer CliApp cachen med clear(), eftersom ny data kan ge andra svar.
 */
public class RedisCache {

    // Hur länge ett sökresultat sparas i Redis, i sekunder (10 min)
    static final int EXPIRATION_TIME = 600;

    // Räknarna som val 6 visar
    private static final String HIT_COUNTER = "stats:cache:hit";
    private static final String MISS_COUNTER = "stats:cache:miss";

    private final RedisClient redis;

    public RedisCache(RedisClient redis) {
        this.redis = redis;
    }

    /**
     * Nyckeln för en fulltextsökning, tex "cache:text:volvo".
     * Små bokstäver, så att Volvo och volvo får samma svar.
     *
     * @param query frågan
     * @return nyckeln i Redis
     */
    static String textKey(String query) {
        return "cache:text:" + query.toLowerCase();
    }

    /**
     * Nyckeln för en vektorsökning, tex "cache:vektor:elbil från usa".
     *
     * @param query frågan
     * @return nyckeln i Redis
     */
    static String vectorKey(String query) {
        return "cache:vektor:" + query.toLowerCase();
    }

    /**
     * Hämtar ett sparat sökresultat och räknar HIT eller MISS (val 6).
     *
     * @param key nyckeln, från textKey eller vectorKey
     * @return svaret (HIT), eller null om det saknas eller tiden gått ut (MISS)
     */
    public String get(String key) {
        String result = redis.get(key);
        redis.incr(result == null ? MISS_COUNTER : HIT_COUNTER);
        return result;
    }

    /**
     * Sparar ett sökresultat. Redis raderar det själv efter 10 minuter.
     *
     * @param key    nyckeln, från textKey eller vectorKey
     * @param result hela utskriften från sökningen
     */
    public void put(String key, String result) {
        redis.setex(key, EXPIRATION_TIME, result);
    }

    /**
     * @param key nyckeln
     * @return antal sekunder tills Redis raderar svaret
     */
    public long secondsLeft(String key) {
        return redis.ttl(key);
    }

    /**
     * Tar bort alla sparade sökresultat. Anropas efter import.
     */
    public void clear() {
        Set<String> keys = redis.keys("cache:*"); // Alla nycklar som börjar med "cache:"
        if (!keys.isEmpty()) {
            redis.del(keys.toArray(new String[0])); // Ta bort dem alla på en gång
        }
    }

    /**
     * Nollställer HIT och MISS när programmet startar, så att val 6 bara gäller
     * den här körningen. De sparade svaren ligger kvar.
     */
    public void resetCounters() {
        redis.set(HIT_COUNTER, "0");
        redis.set(MISS_COUNTER, "0");
    }

    /** @return antal svar från cachen, "0" om ingen HIT skett än */
    public String hits() {
        String hit = redis.get(HIT_COUNTER);
        return hit == null ? "0" : hit;
    }

    /** @return antal sökningar som fick köras mot Atlas, "0" om ingen MISS skett än */
    public String misses() {
        String miss = redis.get(MISS_COUNTER);
        return miss == null ? "0" : miss;
    }
}
