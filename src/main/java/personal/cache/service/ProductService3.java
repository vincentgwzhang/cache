package personal.cache.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import personal.cache.entity.Product;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService3 {

    private final StringRedisTemplate redis;

    private final JsonMapper mapper;
    
    private final Cache<Long, Product> localCache =
            Caffeine
                    .newBuilder()
                    .expireAfterWrite(10, TimeUnit.SECONDS)
                    .maximumSize(1000)
                    .build();

    public Product getProduct(Long id) {

        // 1. 先查 L1 Cache (Caffeine)
        Product l1 = localCache.getIfPresent(id);
        if (l1 != null) {
            log.info("【Caffeine HIT】id={}",id);
            return l1;
        }

        log.info("【CACHE MISS】id= {}", id);

        // 2. 查 L2 Cache (Redis)
        String redisKey = "product:" + id;
        String json = redis.opsForValue().get(redisKey);
        if (json != null) {
            log.info("【L2 HIT】{}", id);
            try {
                Product p = mapper.readValue(json, Product.class);
                localCache.put(id, p); // 回填 L1
                return p;
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        log.info("【L2 MISS】{}", id);

        // 3. 模拟 DB 查询（100ms）
        try { Thread.sleep(100); } catch (Exception ignore) {}
        Product product = new Product(id, "Product-" + id, BigDecimal.valueOf(99.9));

        // 4. 写回 Redis（L2）
        try {
            redis.opsForValue().set(redisKey,
                    mapper.writeValueAsString(product),
                    30, TimeUnit.SECONDS); // TTL 30 秒
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 5. 回填 L1
        localCache.put(id, product);

        return product;
    }
}
