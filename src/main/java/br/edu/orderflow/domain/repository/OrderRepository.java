package br.edu.orderflow.domain.repository;

import br.edu.orderflow.domain.model.Order;

import java.util.List;
import java.util.Optional;

public interface OrderRepository {
    Order save(Order order);

    Optional<Order> findById(String id);

    List<Order> findAll();
}
