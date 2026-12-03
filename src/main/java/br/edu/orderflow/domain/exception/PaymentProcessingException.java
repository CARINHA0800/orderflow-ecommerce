package br.edu.orderflow.domain.exception;

public class PaymentProcessingException extends DomainException {
    public PaymentProcessingException(String message) {
        super(message);
    }
}
