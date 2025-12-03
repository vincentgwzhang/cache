package personal.cache.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import personal.cache.entity.Product;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class ProductService {

    // 本地缓存（最简单版本）
    private final Map<Long, Product> localCache = new HashMap<>();

    public Product getProduct(Long id) {

        // 1. 先查缓存
        if (localCache.containsKey(id)) {
            log.info("CACHE HIT id= {}", id);
            return localCache.get(id);
        }

        log.info("【CACHE MISS】id= {}", id);

        // 2. 模拟耗时数据库查询
        try {
            Thread.sleep(100);
        } catch (Exception ignore) {}

        // 3. 查询结果
        Product product = new Product(id, "Product-" + id, BigDecimal.valueOf(99.9));

        // 4. 放入缓存
        localCache.put(id, product);

        return product;
    }
}
