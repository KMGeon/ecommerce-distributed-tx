package me.geon.tx.products.infrastructure;

import me.geon.tx.products.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
