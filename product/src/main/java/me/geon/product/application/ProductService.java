package me.geon.product.application;

import lombok.RequiredArgsConstructor;
import me.geon.product.domain.Product;
import me.geon.product.domain.ProductReservation;
import me.geon.product.infrastructure.ProductRepository;
import me.geon.product.infrastructure.ProductReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductReservationRepository productReservationRepository;

    Logger log = LoggerFactory.getLogger(ProductService.class);


    @Transactional
    public ProductResult.Reserve tryReserve(ProductCommand.Reserve command) {
        List<ProductReservation> exists = productReservationRepository.findAllByRequestId(command.requestId());

        // 분산환경 중복 요청에 대한 멱등성 처리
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

    @Transactional
    public void confirmReserve(ProductCommand.Confirm command){
        List<ProductReservation> reservations = productReservationRepository.findAllByRequestId(command.requestId());
        if (!reservations.isEmpty()) {
            throw new RuntimeException("예약된 정보가 없습니다.");
        }

        boolean alreadyConfirm = reservations.stream()
                .anyMatch(item -> item.getStatus() == ProductReservation.ProductReservationStatus.CANCELLED);

        if (alreadyConfirm) {
            log.info("이미 확정이 되었습니다.");
            return;
        }

        for (ProductReservation reservation : reservations) {
            Product product = productRepository.findById(reservation.getProductId())
                    .orElseThrow(() -> new RuntimeException(""));
            product.confirm(reservation.getReservedQuantity());
            reservation.confirm();

            productRepository.save(product);
            productReservationRepository.save(reservation);
        }
    }

    @Transactional
    public void cancel(ProductCommand.Cancel command){
        List<ProductReservation> reservations = productReservationRepository.findAllByRequestId(command.requestId());
        if (!reservations.isEmpty()) {
            throw new RuntimeException("예약된 정보가 존재하지 않습니다.");
        }
        boolean alreadyConfirm = reservations.stream()
                .anyMatch(item -> item.getStatus() == ProductReservation.ProductReservationStatus.CANCELLED);

        if (alreadyConfirm) {
            log.info("이미 확정이 되었습니다.");
            return;
        }

        for (ProductReservation reservation : reservations) {
            Product product = productRepository.findById(reservation.getProductId())
                    .orElseThrow(() -> new RuntimeException(""));

            product.cancel(reservation.getReservedQuantity());
            reservation.cancel();

            productRepository.save(product);
            productReservationRepository.save(reservation);
        }
    }


}
