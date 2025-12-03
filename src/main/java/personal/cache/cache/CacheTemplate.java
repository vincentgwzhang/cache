package personal.cache.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
@Slf4j
public class CacheTemplate {

    private static final String ACTUAL_NULL = "__NULL__";

    private final CacheLevel1 l1;
    private final CacheLevel2 l2;
    private final JsonMapper mapper;

    private final ConcurrentHashMap<String, Object> lockMap = new ConcurrentHashMap<>();
    private final CacheMessagePublisher publisher;

    public <T> T get(String redisKey, Long id, Class<T> clazz, Supplier<T> dbLoader) {

        String l1Value = l1.get(redisKey);
        if (l1Value != null) {
            if (ACTUAL_NULL.equals(l1Value)) return null;
            return deserialize(l1Value, clazz);
        }

        String l2Value = l2.get(redisKey);
        if (l2Value != null) {
            if (ACTUAL_NULL.equals(l2Value)) {
                l1.set(redisKey, ACTUAL_NULL);
                return null;
            }
            l1.set(redisKey, l2Value);
            return deserialize(l2Value, clazz);
        }

        Object lock = lockMap.computeIfAbsent(redisKey, k -> new Object());

        synchronized (lock) {

            l1Value = l1.get(redisKey);
            if (l1Value != null) {
                if (ACTUAL_NULL.equals(l1Value)) return null;
                return deserialize(l1Value, clazz);
            }

            l2Value = l2.get(redisKey);
            if (l2Value != null) {
                if (ACTUAL_NULL.equals(l2Value)) {
                    l1.set(redisKey, ACTUAL_NULL);
                    return null;
                }
                l1.set(redisKey, l2Value);
                return deserialize(l2Value, clazz);
            }

            T obj = dbLoader.get();

            int ttl = 600 + ThreadLocalRandom.current().nextInt(60*60*24);

            if (obj == null) {
                l2.set(redisKey, ACTUAL_NULL, ttl);
                l1.set(redisKey, ACTUAL_NULL);
                return null;
            }

            String json = serialize(obj);
            l2.set(redisKey, json, ttl);
            l1.set(redisKey, json);

            return obj;
        }
    }

    public <T> void create(Function<Void, T> dbInserter, String redisKey) {
        dbInserter.apply(null);
        deleteKeyFromAllLevels(redisKey, true);
    }

    public void deleteWithDoubleDelete(String redisKey, Runnable dbUpdater) {
        dbUpdater.run();
        deleteKeyFromAllLevels(redisKey, true);
        try { Thread.sleep(150); } catch (Exception ignored) {}
        deleteKeyFromAllLevels(redisKey, true);
    }

    public void deleteKeyFromAllLevels(String redisKey, boolean notify) {
        l1.delete(redisKey);
        l2.delete(redisKey);

        if (notify) {
            publisher.publish(redisKey);
        }
    }

    private <T> T deserialize(String json, Class<T> clazz) {
        try { return mapper.readValue(json, clazz); }
        catch (Exception e) { return null; }
    }

    private String serialize(Object obj) {
        try { return mapper.writeValueAsString(obj); }
        catch (Exception e) { return null; }
    }
}
