package me.geon.product.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProductFacadeService {

    private final ProductService productService;

    public ProductResult.Reserve tryReserve(ProductCommand.Reserve command) {
        int maxRetries = 3;
        long baseDelayMs = 100;
        
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                return productService.tryReserve(command);
            } catch (ObjectOptimisticLockingFailureException e) {
                if (attempt == maxRetries) {
                    log.error("상품 예약 실패 - 최대 재시도 횟수 초과: {}", command, e);
                    throw new RuntimeException("예약에 실패하였습니다. 잠시 후 다시 시도해주세요.");
                }
                
                long delayMs = calculateBackoffDelay(baseDelayMs, attempt);
                log.warn("상품 예약 실패 (시도 {}/{}), {}ms 후 재시도: {}", attempt, maxRetries, delayMs, e.getMessage());
                
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("재시도 중 인터럽트 발생", ie);
                }
            }
        }
        
        throw new RuntimeException("예약에 실패하였습니다.");
    }


    public void confirmReserve(ProductCommand.Confirm command){
        int tryCount = 0;
        while (tryCount < 3) {
            try {
                productService.confirmReserve(command);
            }catch (ObjectOptimisticLockingFailureException e){
                tryCount++;
            }
        }
    }

    public void cancel(ProductCommand.Cancel command){
        int tryCount = 0;
        while (tryCount < 3) {
            try {
                productService.cancel(command);
            }catch (ObjectOptimisticLockingFailureException e){
                tryCount++;
            }
        }
    }
    
    private long calculateBackoffDelay(long baseDelayMs, int attempt) {
        long exponentialDelay = baseDelayMs * (1L << (attempt - 1));
        double jitter = Math.random() * 0.3;
        return (long) (exponentialDelay * (1 + jitter));
    }
}
