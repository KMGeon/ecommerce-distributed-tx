package me.geon.point.support;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import me.geon.point.domain.Point;
import me.geon.point.infrastructure.PointRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TestDataCreator {
    private final PointRepository pointRepository;

    @PostConstruct
    public void init(){
        pointRepository.save(new Point(1L ,10000L));
    }

}
