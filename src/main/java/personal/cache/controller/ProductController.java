package personal.cache.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import personal.cache.entity.Product;
import personal.cache.service.ProductService8;

@RestController
@RequestMapping("/product")
public class ProductController {

    @Autowired
    private ProductService8 productService8;

    @GetMapping("/{id}")
    public Product getProduct(@PathVariable Long id) {
        return productService8.getProduct(id);
    }

    @PutMapping
    public Product updateProduct(@RequestBody Product product) {
        productService8.updateProduct(product);
        return productService8.getProduct(product.getId());
    }
}
