package personal.cache.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class CacheLevel1 {

    private final Cache<String, String> cache;

    public CacheLevel1() {
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(1, TimeUnit.SECONDS)
                .maximumSize(20000)
                .build();
    }

    public String get(String key) {
        return cache.getIfPresent(key);
    }

    public void set(String key, String value) {
        cache.put(key, value);
    }

    public void delete(String key) {
        cache.invalidate(key);
    }

}
