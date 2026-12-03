package br.edu.orderflow.domain.model;

import java.time.Instant;

public record OrderEvent(OrderStatus status, String description, Instant occurredAt) {
    public static OrderEvent now(OrderStatus status, String description) {
        return new OrderEvent(status, description, Instant.now());
    }
}
