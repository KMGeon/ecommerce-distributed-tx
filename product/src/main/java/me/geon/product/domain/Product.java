package me.geon.product.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long quantity;

    private Long price;

    private Long reservedQuantity;

    @Version
    private Long version;

    public Product() {}

    public Product(Long quantity, Long price) {
        this.quantity = quantity;
        this.price = price;
    }

    public Long reserve(Long requestQty){
        long reservableQty = this.quantity - this.reservedQuantity;
        if(reservableQty < requestQty){
            throw new RuntimeException("예약할 수 있는 수량이 부족합니다.");
        }
        reservedQuantity += requestQty;
        return price * requestQty;
    }


    public Long calculatePrice(Long quantity){
        return quantity * price;
    }

    public void buy(Long quantity){
        System.out.println("quantity = " + quantity);
        if(this.quantity < quantity){
            throw new RuntimeException("재고가 부족합니다.");
        }
        this.quantity = this.quantity - quantity;
    }
}
