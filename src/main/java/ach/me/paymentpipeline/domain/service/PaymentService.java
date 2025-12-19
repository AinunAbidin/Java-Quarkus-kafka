package ach.me.paymentpipeline.domain.service;

import org.hibernate.exception.ConstraintViolationException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import ach.me.paymentpipeline.domain.exception.DuplicatePaymentException;
import ach.me.paymentpipeline.domain.model.PaymentProcessedEvent;
import ach.me.paymentpipeline.domain.model.PaymentRequest;
import ach.me.paymentpipeline.persistence.entity.OutboxEventEntity;
import ach.me.paymentpipeline.persistence.entity.PaymentAuditEntity;
import ach.me.paymentpipeline.persistence.repository.OutboxEventRepository;
import ach.me.paymentpipeline.persistence.repository.PaymentAuditRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class PaymentService {

    @Inject
    PaymentAuditRepository paymentAuditRepository;

    @Inject
    OutboxEventRepository outboxEventRepository;

    @Inject
    PaymentTransformer paymentTransformer;

    @Inject
    ObjectMapper objectMapper;

    @Transactional
    public void process(PaymentRequest request, String rawPayload) {
        if (paymentAuditRepository.findById(request.paymentId()) != null) {
            throw new DuplicatePaymentException(request.paymentId());
        }

        PaymentAuditEntity audit = paymentTransformer.toAudit(request, rawPayload);
        try {
            paymentAuditRepository.persist(audit);
            paymentAuditRepository.flush();
        } catch (PersistenceException e) {
            if (isConstraintViolation(e)) {
                throw new DuplicatePaymentException(request.paymentId());
            }
            throw e;
        }

        PaymentProcessedEvent processedEvent = paymentTransformer.toProcessedEvent(audit);
        OutboxEventEntity outbox = paymentTransformer.toOutbox(audit);
        outbox.payload = toJson(processedEvent);
        outboxEventRepository.persist(outbox);
    }

    private String toJson(PaymentProcessedEvent processedEvent) {
        try {
            return objectMapper.writeValueAsString(processedEvent);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed processed payment event", e);
        }
    }

    private boolean isConstraintViolation(Exception e) {
        Throwable cause = e;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }
}
