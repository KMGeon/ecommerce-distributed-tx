package me.geon.point.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.geon.point.domain.Point;
import me.geon.point.domain.PointReservation;
import me.geon.point.infrastructure.PointRepository;
import me.geon.point.infrastructure.PointReservationRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class PointFacadeService {

    private final PointService pointService;

    public void tryReserve(PointCommand.Reserve command) {
        executeWithRetry(() -> pointService.tryReserve(command), "예약에 실패하였습니다.");
    }

    public void confirmReserve(PointCommand.Confirm command) {
        executeWithRetry(() -> pointService.confirm(command), "확정에 실패하였습니다.");
    }

    public void cancel(PointCommand.Cancel command) {
        executeWithRetry(() -> pointService.cancel(command), "취소에 실패하였습니다.");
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
