package me.geon.order.infrastructure.point;

public class PointApiRequest {
    public record Reserve(String requestId, Long userId, Long reserveAmount){}
    public record Confirm(String requestId){}
    public record Cancel(String requestId){}
}
