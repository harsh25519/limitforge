package dev.hkb.limitforge.core.storage.redis.script;

import redis.clients.jedis.Jedis;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class RedisScriptLoader {

    public String loadScript(String resourcePath) {

        try (InputStream inputStream = getClass().getClassLoader().getResourceAsStream(resourcePath)) {

            if (inputStream == null) {
                throw new IllegalArgumentException("Redis script not found: " + resourcePath);
            }
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);

        } catch (IOException e) {
            throw new IllegalStateException("Failed to read Redis script: " + resourcePath, e);
        }
    }

    public String load(Jedis jedis, String script) {
        if (jedis == null || script == null || script.isBlank()) {
            throw new IllegalArgumentException("Redis script cannot be empty");
        }

        return jedis.scriptLoad(script);
    }
}
