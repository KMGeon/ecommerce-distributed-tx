package me.geon.order.infrastructure.point;

import lombok.RequiredArgsConstructor;
import me.geon.order.infrastructure.product.ProductBuyApiRequest;
import me.geon.order.infrastructure.product.ProductBuyApiResponse;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@RequiredArgsConstructor
public class PointApiClient {
    private final RestClient restClient;

    @Retryable(
            retryFor = {Exception.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 500)
    )
    public void use(PointApiRequest.PointUseRequest request){
         restClient
                .post()
                .uri("/point/use")
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

    @Retryable(
            retryFor = {Exception.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 500)
    )
    public void cancel(PointApiRequest.PointUseCancelRequest request){
        restClient
                .post()
                .uri("/point/cancel")
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }
}
