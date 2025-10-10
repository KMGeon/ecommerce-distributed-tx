package me.geon.tx.order.infrastructure;

import me.geon.tx.order.domain.Order;
import org.springframework.data.repository.CrudRepository;

public interface OrderRepository extends CrudRepository<Order, Long> {
}
