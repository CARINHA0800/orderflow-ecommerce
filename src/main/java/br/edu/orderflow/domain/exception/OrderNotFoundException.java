package br.edu.orderflow.domain.exception;

public class OrderNotFoundException extends DomainException {
    public OrderNotFoundException(String orderId) {
        super("Pedido não encontrado: " + orderId);
    }
}
