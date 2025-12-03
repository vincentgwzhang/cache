package personal.cache.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import personal.cache.cache.CacheTemplate;
import personal.cache.entity.Product;
import personal.cache.repository.ProductRepository;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProductService8 {

    private final CacheTemplate cacheTemplate;
    private final ProductRepository repository;

    public Product getProduct(Long id) {
        return cacheTemplate.get(
                "product:" + id,
                id,
                Product.class,
                () -> repository.findById(id).orElse(null)
        );
    }

    public void createProduct(Product p) {
        cacheTemplate.create(
                v -> repository.save(p),
                "product:" + p.getId()
        );
    }

    public void updateProduct(Product p) {
        cacheTemplate.deleteWithDoubleDelete(
                "product:" + p.getId(),
                () -> repository.save(p)
        );
    }

    public void deleteProduct(Long id) {
        cacheTemplate.deleteWithDoubleDelete(
                "product:" + id,
                () -> repository.deleteById(id)
        );
    }
}
