package ach.me.paymentpipeline.domain.exception;

public class DuplicatePaymentException extends RuntimeException {
    public DuplicatePaymentException(String paymentId) {
        super("Duplicate paymentId: " + paymentId);
    }
}
