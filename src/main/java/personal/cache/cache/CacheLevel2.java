package personal.cache.cache;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class CacheLevel2 {

    private final StringRedisTemplate redis;

    public String get(String key) {
        return redis.opsForValue().get(key);
    }

    public void set(String key, String value, int ttlSeconds) {
        redis.opsForValue().set(key, value, ttlSeconds, TimeUnit.SECONDS);
    }

    public void delete(String key) {
        redis.delete(key);
    }
}
