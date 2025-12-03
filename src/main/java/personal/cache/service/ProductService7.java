package personal.cache.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import personal.cache.entity.Product;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class ProductService7 {

    // ---------------------------
    // L1 Cache - Caffeine
    // ---------------------------
    private final Cache<Long, Product> localCache = Caffeine.newBuilder()
            .expireAfterWrite(10, TimeUnit.SECONDS)
            .maximumSize(1000)
            .build();

    // ---------------------------
    // L2 Cache - Redis
    // ---------------------------
    @Autowired
    private StringRedisTemplate redis;
    private final JsonMapper mapper = new JsonMapper();

    // ---------------------------
    // 锁 - 防缓存击穿（SingleFlight）
    // ---------------------------
    private final Map<Long, Object> keyLockMap = new ConcurrentHashMap<>();

    // ==================================================
    // CREATE：创建 Product + 延迟双删
    // ==================================================
    public void createProduct(Product product) {

        Long id = product.getId();
        String redisKey = "product:" + id;

        // 1) 写入 DB
        if (!insertDb(product)) {
            log.error("【DB INSERT FAILED】id={}", id);
            return;
        }
        log.info("【DB INSERTED】{}", id);

        // 2) 删除缓存（防止脏 cache）
        redis.delete(redisKey);
        localCache.invalidate(id);
        log.info("【CACHE DELETE #1 - CREATE】{}", id);

        // 3) 延迟双删
        try { Thread.sleep(150); } catch (Exception ignore) {}

        redis.delete(redisKey);
        localCache.invalidate(id);
        log.info("【CACHE DELETE #2 - CREATE】{}", id);
    }


    public Product getProduct(Long id) {

        // ========================================================
        // 1) L1 缓存
        // ========================================================
        Product l1 = localCache.getIfPresent(id);
        if (l1 != null) {
            log.info("【L1 HIT】{}", id);

            if ("__NULL__".equals(l1.getName())) {
                return null;
            }
            return l1;
        }
        log.info("【L1 MISS】{}", id);


        // ========================================================
        // 2) L2 缓存（Redis）
        // ========================================================
        String redisKey = "product:" + id;
        String json = redis.opsForValue().get(redisKey);

        if (json != null) {
            log.info("【L2 HIT】{}", id);

            // 空对象缓存
            if ("__NULL__".equals(json)) {
                return null;
            }

            try {
                Product p = mapper.readValue(json, Product.class);
                localCache.put(id, p); // 回填 L1
                return p;
            } catch (Exception ignore) {}
        }
        log.info("【L2 MISS】{}", id);


        // ========================================================
        // 3) SingleFlight - 热点 key 加锁
        // ========================================================
        Object lock = keyLockMap.computeIfAbsent(id, k -> new Object());

        synchronized (lock) {

            // 再检查 L1（等待锁期间别人可能已经写入）
            Product againL1 = localCache.getIfPresent(id);
            if (againL1 != null) {
                log.info("【L1 HIT after locking】{}", id);

                if ("__NULL__".equals(againL1.getName())) {
                    return null;
                }
                return againL1;
            }

            // 再检查 L2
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


            // ========================================================
            // 4) 只有一个线程能查 DB（真正的 SingleFlight）
            // ========================================================
            log.info("【DB QUERY (SingleFlight)】 {}", id);

            try { Thread.sleep(100); } catch (Exception ignore) {}

            Product product = mockDbQuery(id);


            // ========================================================
            // 5) DB MISS → 空对象缓存（防穿透）
            // ========================================================
            if (product == null) {
                log.info("【DB MISS → NULL CACHE】 {}", id);
                int ttl = 30 + ThreadLocalRandom.current().nextInt(10); // 30~39 秒，防雪崩
                redis.opsForValue().set(redisKey, "__NULL__", ttl, TimeUnit.SECONDS);
                localCache.put(id, new Product(id, "__NULL__", BigDecimal.ZERO));
                return null;
            }


            // ========================================================
            // 6) DB 命中 → 写入缓存 + 随机 TTL（防雪崩）
            // ========================================================
            int ttl = 30 + ThreadLocalRandom.current().nextInt(10); // 30~39 秒

            try {
                redis.opsForValue().set(
                        redisKey,
                        mapper.writeValueAsString(product),
                        ttl,
                        TimeUnit.SECONDS
                );
            } catch (Exception ignore) {}

            localCache.put(id, product);

            return product;
        }
    }

    // ==============================
    // 写入逻辑（支持延迟双删）
    // ==============================
    public void updateProduct(Product newProduct) {

        Long id = newProduct.getId();
        String redisKey = "product:" + id;

        // ------------------------
        // 1) 更新数据库（权威源）
        // ------------------------
        boolean success = updateDb(newProduct);
        if (!success) {
            log.error("【DB UPDATE FAILED】id={}", id);
            return;
        }
        log.info("【DB UPDATED】{}", id);


        // ------------------------
        // 2) 第一次删除缓存（立即）
        // ------------------------
        redis.delete(redisKey);
        localCache.invalidate(id);
        log.info("【CACHE DELETE #1】{}", id);


        // ------------------------
        // 3) 延迟双删（100~200ms）
        // ------------------------
        try {
            Thread.sleep(150);   // 建议 100~200ms
        } catch (Exception ignore) {}

        redis.delete(redisKey);
        localCache.invalidate(id);
        log.info("【CACHE DELETE #2】{}", id);

        // --- 完成 ---
    }

    // ==================================================
    // DELETE：删除 Product + 延迟双删
    // ==================================================
    public void deleteProduct(Long id) {

        String redisKey = "product:" + id;

        // 1) 删除数据库
        if (!deleteDb(id)) {
            log.error("【DB DELETE FAILED】id={}", id);
            return;
        }
        log.info("【DB DELETED】{}", id);

        // 2) 删除缓存
        redis.delete(redisKey);
        localCache.invalidate(id);
        log.info("【CACHE DELETE #1 - DELETE】{}", id);

        // 3) 延迟双删
        try { Thread.sleep(150); } catch (Exception ignore) {}

        redis.delete(redisKey);
        localCache.invalidate(id);
        log.info("【CACHE DELETE #2 - DELETE】{}", id);
    }


    private boolean insertDb(Product p) {
        try { Thread.sleep(80); } catch (Exception ignore) {}
        return true;
    }

    private boolean updateDb(Product p) {
        try { Thread.sleep(80); } catch (Exception ignore) {}
        return true;
    }

    private boolean deleteDb(Long id) {
        try { Thread.sleep(80); } catch (Exception ignore) {}
        return true;
    }

    // 模拟数据库（100ms延迟）
    private Product mockDbQuery(Long id) {
        if (id <= 0 || id > 1000) {
            return null; // 不存在
        }
        return new Product(id, "Product-" + id, BigDecimal.valueOf(99.9));
    }
}
