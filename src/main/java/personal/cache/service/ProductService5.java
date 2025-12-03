package personal.cache.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import personal.cache.entity.Product;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService5 {

    private final Cache<Long, Product> localCache = Caffeine.newBuilder().expireAfterWrite(10, TimeUnit.SECONDS).maximumSize(1000).build();
    private final StringRedisTemplate redis;
    private final JsonMapper mapper;
    private final Map<Long, Object> keyLockMap = new ConcurrentHashMap<>();


    public Product getProduct(Long id) {
        Product l1 = localCache.getIfPresent(id);
        if (l1 != null) {
            log.info("【L1 HIT】{}", id);
            if ("__NULL__".equals(l1.getName())) {
                return null;
            }
            return l1;
        }
        log.info("【L1 MISS】{}", id);

        String redisKey = "product:" + id;
        String json = redis.opsForValue().get(redisKey);
        if (json != null) {
            log.info("【L2 HIT】{}", id);
            if ("__NULL__".equals(json)) {
                return null;
            }
            try {
                Product p = mapper.readValue(json, Product.class);
                localCache.put(id, p);
                return p;
            } catch (Exception ignore) {}
        }

        log.info("【L2 MISS】{}", id);

        Object lock = keyLockMap.computeIfAbsent(id, k -> new Object());

        synchronized (lock) {
            Product againL1 = localCache.getIfPresent(id);
            if (againL1 != null) {
                log.info("【L1 HIT after locking】{}", id);
                if ("__NULL__".equals(againL1.getName())) {
                    return null;
                }
                return againL1;
            }

            String againJson = redis.opsForValue().get(redisKey);
            if (againJson != null) {
                log.info("【L2 HIT after locking】{}", id);
                if ("__NULL__".equals(againJson)) {
                    return null;
                }
                try {
                    Product p = mapper.readValue(againJson, Product.class);
                    localCache.put(id, p);
                    return p;
                } catch (Exception ignore) {}
            }

            log.info("【DB QUERY (SingleFlight)】 {}", id);

            try { Thread.sleep(100); } catch (Exception ignore) {}
            Product product = mockDbQuery(id);

            if (product == null) {
                log.info("【DB MISS - NULL CACHE】 {}", id);
                redis.opsForValue().set(redisKey, "__NULL__", 30, TimeUnit.SECONDS);
                localCache.put(id, new Product(id, "__NULL__", BigDecimal.ZERO));
                return null;
            }

            try {
                redis.opsForValue().set(redisKey, mapper.writeValueAsString(product), 30, TimeUnit.SECONDS);
            } catch (Exception ignore) {}
            localCache.put(id, product);

            return product;
        }
    }

    private Product mockDbQuery(Long id) {
        if (id <= 0 || id > 1000) {
            return null;
        }
        return new Product(id, "Product-" + id, BigDecimal.valueOf(99.9));
    }
}
