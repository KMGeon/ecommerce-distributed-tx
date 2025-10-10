package me.geon.tx.point.application;

import lombok.RequiredArgsConstructor;
import me.geon.tx.point.domain.Point;
import me.geon.tx.point.infrastructure.PointRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PointService {
    private final PointRepository pointRepository;

    @Transactional
    public void use(Long userId, Long amount){
        Point point = pointRepository.findByUserId(userId);
        if (point == null) throw new RuntimeException("포인트가 존재하지 않습니다.");

        point.use(amount);
        pointRepository.save(point);
    }
}
