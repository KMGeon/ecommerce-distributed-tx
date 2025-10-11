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
        int tryCnt = 0;
        while (tryCnt < 3) {
            try {
                return productService.tryReserve(command);
            } catch (ObjectOptimisticLockingFailureException e) {
                tryCnt++;
            }
        }
        throw new RuntimeException("예약에 실패아셨습니다.");
    }

    public void confirm(ProductCommand.Confirm command){
        executeWithRetry(() -> productService.confirm(command), "확정에 실패하였습니다.");
    }

    public void cancel(ProductCommand.Cancel command){
        executeWithRetry(() -> productService.cancel(command), "취소에 실패하였습니다.");
    }

    private void executeWithRetry(Runnable operation, String errorMessage) {
        int tryCnt = 0;
        while (tryCnt < 3) {
            try {
                operation.run();
                return;
            } catch (ObjectOptimisticLockingFailureException e) {
                tryCnt++;
            }
        }
        throw new RuntimeException(errorMessage);
    }
}
