package me.geon.point.interfaces;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.geon.point.application.PointFacadeService;
import me.geon.point.application.RedisLockService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequiredArgsConstructor
public class PointController {

    private final PointFacadeService facadeService;
    private final RedisLockService redisLockService;

    @PostMapping("/point/reserve")
    public void reserve(@RequestBody PointRequest.Reserve request) {
        executeWithLock("point:" + request.requestId(), request.requestId(),
                () -> facadeService.tryReserve(request.toCommand()));
    }

    @PostMapping("/point/confirm")
    public void confirm(@RequestBody PointRequest.Confirm request) {
        executeWithLock("point:" + request.requestId(), request.requestId(),
                () -> facadeService.confirmReserve(request.toCommand()));
    }

    @PostMapping("/point/cancel")
    public void cancel(@RequestBody PointRequest.Cancel request) {
        executeWithLock("point:" + request.requestId(), request.requestId(),
                () -> facadeService.cancel(request.toCommand()));
    }

    private void executeWithLock(String lockKey, String requestId, Runnable operation) {
        boolean acquiredLock = redisLockService.tryLock(lockKey, requestId);
        if (!acquiredLock) {
            throw new RuntimeException("락 획득에 실패하였습니다.");
        }
        try {
            operation.run();
        } finally {
            redisLockService.releaseLock(lockKey);
        }
    }
}
