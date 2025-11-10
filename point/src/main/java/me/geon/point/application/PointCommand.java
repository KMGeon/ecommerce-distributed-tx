package me.geon.point.application;

public class PointCommand {
    public record PointUseCommand(
            String requestId,
            Long userId,
            Long amount
    ) {
    }
    public record PointUseCancelCommand(
            String requestId
    ) {
    }
}
