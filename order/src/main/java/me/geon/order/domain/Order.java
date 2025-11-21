package me.geon.order.domain;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Getter
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    public Order() {
        this.status = OrderStatus.CREATED;
    }

    public enum OrderStatus {
        CREATED, REQUEST, COMPLETED, FAIL
    }

    public void complete(){
        this.status = OrderStatus.COMPLETED;
    }

    public void request(){
        if(status != OrderStatus.CREATED){
            throw new RuntimeException("잘못된 요청입니다.");
        }
        status = OrderStatus.REQUEST;
    }

    public void fail(){
        if(status != OrderStatus.REQUEST){
            throw new RuntimeException("잘못된 요청입니다.");
        }
        status = OrderStatus.FAIL;
    }
}
