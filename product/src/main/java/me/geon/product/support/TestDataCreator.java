package me.geon.product.support;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import me.geon.product.domain.Product;
import me.geon.product.infrastructure.ProductRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TestDataCreator {
    private final ProductRepository productRepository;

    @PostConstruct
    public void inti(){
        Product p1 = new Product(100L, 100L);
        Product p2 = new Product(100L, 200L);
        productRepository.save(p1);
        productRepository.save(p2);
    }
}
