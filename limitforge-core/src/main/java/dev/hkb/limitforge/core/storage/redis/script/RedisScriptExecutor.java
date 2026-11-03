package dev.hkb.limitforge.core.storage.redis.script;

import dev.hkb.limitforge.core.storage.redis.dto.RedisScriptResult;
import dev.hkb.limitforge.core.storage.redis.util.RedisUtils;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisDataException;

import java.util.List;

public class RedisScriptExecutor {

    public RedisScriptResult execute(Jedis jedis, String script, String scriptSha, List<String> keys, List<String> args) {
        try {
            Object result = jedis.evalsha(scriptSha, keys, args);
            return new RedisScriptResult(result, scriptSha);

        } catch (JedisDataException e) {
            if (!RedisUtils.isNoScriptError(e)) {
                throw e;
            }

            String newSha = jedis.scriptLoad(script);
            Object result = jedis.evalsha(newSha, keys, args);

            return new RedisScriptResult(result, newSha);
        }
    }
}
