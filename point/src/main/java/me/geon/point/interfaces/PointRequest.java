package me.geon.point.interfaces;

import me.geon.point.application.PointCommand;

public class PointRequest {
    public record PointUseCancelRequest(String requestId) {

        public PointCommand.PointUseCancelCommand toCommand() {
            return new PointCommand.PointUseCancelCommand(requestId);
        }
    }
    public record PointUseRequest(
            String requestId,
            Long userId,
            Long amount
    ) {

        public PointCommand.PointUseCommand toCommand() {
            return new PointCommand.PointUseCommand(
                    requestId,
                    userId,
                    amount
            );
        }
    }
}
