package dokumentlasaren;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// Testar nycklarna som cachen sparar sökresultaten under.
// Själva hämtningen och sparandet kräver Redis och testas inte här.
class RedisCacheTest {

    @Test
    void sammaFragaMedOlikaBokstaverFarSammaNyckel() {
        assertEquals("cache:text:volvo", RedisCache.textKey("Volvo"));
        assertEquals(RedisCache.textKey("VOLVO"), RedisCache.textKey("volvo"));
    }

    @Test
    void textOchVektorFarOlikaNycklar() {
        assertEquals("cache:vektor:elbil från usa", RedisCache.vectorKey("Elbil från USA"));
        assertNotEquals(RedisCache.textKey("elbil"), RedisCache.vectorKey("elbil"));
    }

    @Test
    void allaNycklarTomsAvClear() {
        // clear() tar bort "cache:*", så båda sorternas nycklar måste börja så
        assertTrue(RedisCache.textKey("x").startsWith("cache:"));
        assertTrue(RedisCache.vectorKey("x").startsWith("cache:"));
    }
}
