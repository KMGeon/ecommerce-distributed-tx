package me.geon.product.interfaces;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.geon.product.application.ProductBuyCancelResult;
import me.geon.product.application.ProductBuyResult;
import me.geon.product.application.ProductService;
import me.geon.product.application.RedisLockService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final RedisLockService redisLockService;


    @PostMapping("/product/buy")
    public ProductBuyResponse buy(@RequestBody ProductBuyRequest request) {
        String key ="product:" + request.requestId();
        boolean acquiredLock = redisLockService.tryLock(key, request.requestId());
        if(!acquiredLock) throw new RuntimeException("락 획득에 실패하였습니다.");

        try {
            ProductBuyResult buyProduct = productService.buy(request.toCommand());
            return new ProductBuyResponse(buyProduct.totalPrice());
        }finally {
            redisLockService.releaseLock(key);
        }

    }

    @PostMapping("/product/cancel")
    public ProductCancelResponse cancel(@RequestBody ProductCancelRequest request) {
        String lockKey = "product:orchestration:" + request.requestId();
        boolean lockAcquired = redisLockService.tryLock(lockKey, request.requestId());

        if (!lockAcquired){
            throw new RuntimeException("락 획득에 실패하였습니다.");
        }

        try {
            ProductBuyCancelResult cancelResult = productService.cancel(request.toCommand());

            return new ProductCancelResponse(cancelResult.totalPrice());
        }finally {
            redisLockService.releaseLock(lockKey);
        }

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
