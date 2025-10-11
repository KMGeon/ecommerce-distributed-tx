package me.geon.point.interfaces;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.geon.point.application.PointCommand;
import me.geon.point.application.PointFacadeService;
import org.springframework.web.bind.annotation.RestController;

public class PointRequest {
    public record Reserve(String requestId, Long userId, Long reserveAmount){
        public PointCommand.Reserve toCommand(){
            return new PointCommand.Reserve(requestId, userId, reserveAmount);
        }
    }
    public record Confirm(String requestId){
        public PointCommand.Confirm toCommand(){
            return new PointCommand.Confirm(requestId);
        }
    }
    public record Cancel(String requestId){
        public PointCommand.Cancel toCommand(){
            return new PointCommand.Cancel(requestId);
        }
    }
}
