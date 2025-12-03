package personal.cache.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import personal.cache.entity.Product;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class ProductService2 {

    private final Cache<Long, Product> localCache =
            Caffeine
                    .newBuilder()
                    .expireAfterWrite(10, TimeUnit.SECONDS)
                    .maximumSize(1000)
                    .build();

    public Product getProduct(Long id) {

        // 1. 尝试从缓存读取
        Product cached = localCache.getIfPresent(id);
        if (cached != null) {
            //log.info("【Caffeine HIT】id={}",id);
            return cached;
        }

        log.info("【CACHE MISS】id= {}", id);

        // 2. 模拟数据库查询
        try { Thread.sleep(100); } catch (Exception ignore) {}

        Product product = new Product(id, "Product-" + id, BigDecimal.valueOf(99.9));

        // 3. 放入缓存
        localCache.put(id, product);

        return product;
    }
}
