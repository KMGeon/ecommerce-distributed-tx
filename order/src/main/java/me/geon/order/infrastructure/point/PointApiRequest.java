package me.geon.order.infrastructure.point;


public class PointApiRequest {
    public record PointUseCancelRequest(String requestId) {
    }
    public record PointUseRequest(
            String requestId,
            Long userId,
            Long amount
    ) {
    }
}
