package me.geon.product.interfaces;

import lombok.RequiredArgsConstructor;
import me.geon.product.application.ProductFacadeService;
import me.geon.product.application.ProductResult;
import me.geon.product.application.RedisLockService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ProductController {

    private final ProductFacadeService facadeService;
    private final RedisLockService redisLockService;

    @PostMapping("/product/reserve")
    public ProductResponse.Reserve reserve(@RequestBody ProductRequest.Reserve request) {
        String key ="product:" + request.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, request.requestId());

        if(!acquiredLock) throw new RuntimeException("락 획득에 실패하였습니다.");

        try {
            ProductResult.Reserve result = facadeService.tryReserve(request.toCommand());
            return new ProductResponse.Reserve(result.totalPrice());
        }finally {
            redisLockService.releaseLock(key);
        }

    }

    @PostMapping("/product/confirm")
    public void confirm(@RequestBody ProductRequest.Confirm request) {
        String key ="product:" + request.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, request.requestId());
        if(!acquiredLock) throw new RuntimeException("락 획득에 실패하였습니다.");
        try {
            facadeService.confirmReserve(request.toCommand());
        }finally {
            redisLockService.releaseLock(key);
        }
    }

    @PostMapping("/product/cancel")
    public void cancel(@RequestBody ProductRequest.Cancel request) {
        String key ="product:" + request.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, request.requestId());
        if(!acquiredLock) throw new RuntimeException("락 획득에 실패하였습니다.");
        try {
            facadeService.cancel(request.toCommand());
        }finally {
            redisLockService.releaseLock(key);
        }
    }
}
