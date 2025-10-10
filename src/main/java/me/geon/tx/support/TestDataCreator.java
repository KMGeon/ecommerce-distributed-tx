package me.geon.tx.support;

import me.geon.tx.point.domain.Point;
import me.geon.tx.point.infrastructure.PointRepository;
import me.geon.tx.products.domain.Product;
import me.geon.tx.products.infrastructure.ProductRepository;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;

@Component
public class TestDataCreator {
    
    private final PointRepository pointRepository;
    private final ProductRepository productRepository;
    
    public TestDataCreator(PointRepository pointRepository, ProductRepository productRepository) {
        this.pointRepository = pointRepository;
        this.productRepository = productRepository;
    }
    
    @PostConstruct
    public void createTestData() {
        pointRepository.save(new Point(1L, 10000L));
        
        Product product1 = new Product(100L, 100L);
        Product product2 = new Product(100L, 200L);
        
        productRepository.save(product1);
        productRepository.save(product2);
    }
}
