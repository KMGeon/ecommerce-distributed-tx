package me.geon.order.application;

import lombok.RequiredArgsConstructor;
import me.geon.order.application.dto.OrderDto;
import me.geon.order.application.dto.PlaceOrderCommand;
import me.geon.order.infrastructure.point.PointApiClient;
import me.geon.order.infrastructure.point.PointApiRequest;
import me.geon.order.infrastructure.product.*;
import org.springframework.stereotype.Component;

import java.awt.*;

@Component
@RequiredArgsConstructor
public class OrderCoordinator {
    private final OrderService orderService;
    private final ProductApiClient productApiClient;
    private final PointApiClient pointApiClient;

    public void placeOrder(PlaceOrderCommand command) {
        orderService.request(command.orderId());
        OrderDto orderDto = orderService.getOrder(command.orderId());

        try {
            ProductBuyApiRequest productBuyApiRequest = new ProductBuyApiRequest(
                    command.orderId().toString(),
                    orderDto.items().stream()
                            .map(item -> new ProductBuyApiRequest.ProductInfo(item.productId(), item.quantity()))
                            .toList()
            );
            ProductBuyApiResponse buyApiResponse = productApiClient.buy(productBuyApiRequest);

            PointApiRequest.PointUseRequest pointUseApiRequest = new PointApiRequest.PointUseRequest(
                    command.orderId().toString(),
                    1L,
                    buyApiResponse.totalPrice()
            );
            pointApiClient.use(pointUseApiRequest);

            orderService.complete(command.orderId());
        } catch (Exception ex) {
            ex.printStackTrace();
            rollback(command);
        }

    }

    public void rollback(PlaceOrderCommand command) {
        ProductCancelApiRequest productBuyCancelApiRequest = new ProductCancelApiRequest(command.orderId().toString());
        ProductCancelApiResponse productCancelApiResponse = productApiClient.cancel(productBuyCancelApiRequest);

        if (productCancelApiResponse.totalPrice() > 0) {
            PointApiRequest.PointUseCancelRequest pointUseCancelApiRequest = new PointApiRequest.PointUseCancelRequest(command.orderId().toString());
            pointApiClient.cancel(pointUseCancelApiRequest);
        }

        orderService.fail(command.orderId());
    }
}
