package me.geon.point.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.geon.point.domain.Point;
import me.geon.point.domain.PointReservation;
import me.geon.point.infrastructure.PointRepository;
import me.geon.point.infrastructure.PointReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PointService {

    private final PointRepository pointRepository;
    private final PointReservationRepository pointReservationRepository;


    @Transactional
    public void tryReserve(PointCommand.Reserve command){
        PointReservation reservation = pointReservationRepository.findByRequestId(command.requestId());
        
        if (reservation != null) {
            log.info("이미 예약된 요청입니다.");
            return;
        }

        Point point = pointRepository.findByUserId(command.userId());

        point.reserve(command.reserveAmount());
        pointReservationRepository.save(
                new PointReservation(
                        command.requestId(),
                        point.getId(),
                        command.reserveAmount()
                )
        );
    }
    
    @Transactional
    public void confirm(PointCommand.Confirm command){
        PointReservation reservation = pointReservationRepository.findByRequestId(command.requestId());

        if (reservation == null) {
            throw new RuntimeException("예약내역이 존재하지 않습니다.");
        }

        if (reservation.getStatus() == PointReservation.PointReservationStatus.CONFIRMED){
            log.info("이미 확정된 예약입니다.");
            return;
        }

        Point point = pointRepository.findById(reservation.getPointId()).orElseThrow(() -> new RuntimeException(""));
        point.confirm(reservation.getReservedAmount());
        reservation.confirm();
        pointRepository.save(point);
        pointReservationRepository.save(reservation);
    }

    @Transactional
    public void cancel(PointCommand.Cancel command) {
        PointReservation reservation = pointReservationRepository.findByRequestId(command.requestId());
        if (reservation == null) throw new RuntimeException("예약내역이 존재하지 않습니다.");
        if (reservation.getStatus() == PointReservation.PointReservationStatus.CANCELLED){
            log.info("이미 취소된 예약입니다.");
            return;
        }

        Point point = pointRepository.findById(reservation.getPointId()).orElseThrow(() -> new RuntimeException(""));
        point.cancel(reservation.getReservedAmount());
        reservation.cancel();
        pointRepository.save(point);
        pointReservationRepository.save(reservation);
    }
}
