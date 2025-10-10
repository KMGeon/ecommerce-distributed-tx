package me.geon.product.application;

import lombok.RequiredArgsConstructor;
import me.geon.product.domain.Product;
import me.geon.product.domain.ProductReservation;
import me.geon.product.infrastructure.ProductRepository;
import me.geon.product.infrastructure.ProductReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductReservationRepository productReservationRepository;


    @Transactional
    public ProductResult.Reserve tryReserve(ProductCommand.Reserve command) {
        List<ProductReservation> exists = productReservationRepository.findAllByRequestId(command.requestId());

        if (!exists.isEmpty()) {
            return new ProductResult.Reserve(exists.stream()
                    .mapToLong(ProductReservation::getReservedPrice)
                    .sum());
        }

        long totalPrice = 0L;
        for (ProductCommand.ReserveItem item : command.items()) {
            Product product = productRepository.findById(item.productId()).orElseThrow();

            Long price = product.reserve(item.reserveQuantity());
            totalPrice += price;

            productRepository.save(product);
            productReservationRepository.save(
                    new ProductReservation(
                            command.requestId(),
                            item.productId(),
                            item.reserveQuantity(),
                            price
                    )
            );
        }
        return new ProductResult.Reserve(totalPrice);
    }
}
