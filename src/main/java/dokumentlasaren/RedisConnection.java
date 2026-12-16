package dokumentlasaren;

import redis.clients.jedis.RedisClient;

public final class RedisConnection implements AutoCloseable {

    private final RedisClient redisClient;

    public RedisConnection() {
        this.redisClient = RedisClient.create("localhost", 6379);
    }

    public RedisClient getClient() {
        return redisClient;
    }

    public String ping() {
        return redisClient.ping();
    }

    @Override
    public void close() {
        redisClient.close();
    }
}
