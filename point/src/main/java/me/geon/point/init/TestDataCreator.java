package me.geon.point.init;


import jakarta.annotation.PostConstruct;
import me.geon.point.domain.Point;
import me.geon.point.infrastructure.PointRepository;
import org.springframework.stereotype.Component;

@Component
public class TestDataCreator {

    private final PointRepository pointRepository;

    public TestDataCreator(PointRepository pointRepository) {
        this.pointRepository = pointRepository;
    }

    @PostConstruct
    public void createTestData() {
        pointRepository.save(new Point(1L, 10000L));
    }
}