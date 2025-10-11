package me.geon.order.application;

import lombok.RequiredArgsConstructor;
import me.geon.order.application.dto.OrderDto;
import me.geon.order.application.dto.PlaceOrderCommand;
import me.geon.order.infrastructure.point.PointApiClient;
import me.geon.order.infrastructure.point.PointApiRequest;
import me.geon.order.infrastructure.product.ProductApiClient;
import me.geon.order.infrastructure.product.ProductApiRequest;
import me.geon.order.infrastructure.product.ProductApiResponse;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderCoordinator {
    private final OrderService orderService;
    private final ProductApiClient productApiClient;
    private final PointApiClient pointApiClient;


    public void placeOrder(PlaceOrderCommand command) {
        reserve(command.orderId());
        confirm(command.orderId());
    }

    private void reserve(Long orderId) {
        String requestId = orderId.toString();
        orderService.reserve(orderId);
        try {
            OrderDto orderInfo = orderService.getOrder(orderId);
            System.out.println("orderInfo = " + orderInfo);

            ProductApiRequest.Reserve productReserveApiRequest = new ProductApiRequest.Reserve(
                    requestId,
                    orderInfo.orderItems().stream()
                            .map(
                                    orderItem -> new ProductApiRequest.ReserveItem(
                                            orderItem.productId(),
                                            orderItem.quantity()
                                    )
                            ).toList()
            );
            ProductApiResponse.Reserve productReserveApiResponse = productApiClient.reserveProduct(productReserveApiRequest);
            PointApiRequest.Reserve pointReserveApiRequest = new PointApiRequest.Reserve(
                    requestId,
                    1L,
                    productReserveApiResponse.totalPrice()
            );
            pointApiClient.reservePoint(pointReserveApiRequest);

        } catch (Exception e) {
            orderService.cancel(orderId);

            productApiClient.cancelProduct(new ProductApiRequest.Cancel(requestId));
            pointApiClient.cancelPoint(new PointApiRequest.Cancel(requestId));
        }
    }

    public void confirm(Long orderId) {
        String requestId = orderId.toString();
        try {
            productApiClient.confirmProduct(new ProductApiRequest.Confirm(requestId));
            pointApiClient.confirmPoint((new PointApiRequest.Confirm(requestId)));
            orderService.confirm(orderId);
        } catch (Exception e) {
            orderService.pending(orderId);
        }
    }

}
