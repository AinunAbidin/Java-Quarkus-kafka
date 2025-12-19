package ach.me.paymentpipeline.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;

import ach.me.paymentpipeline.common.HashUtil;
import ach.me.paymentpipeline.domain.model.OutboxStatus;
import ach.me.paymentpipeline.domain.model.PaymentProcessedEvent;
import ach.me.paymentpipeline.domain.model.PaymentRequest;
import ach.me.paymentpipeline.domain.model.PaymentStatus;
import ach.me.paymentpipeline.persistence.entity.OutboxEventEntity;
import ach.me.paymentpipeline.persistence.entity.PaymentAuditEntity;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class PaymentTransformer {

    private static final BigDecimal MDR = new BigDecimal("0.015"); // 1.5%
    private static final int RAW_PAYLOAD_LIMIT = 2000;

    public PaymentAuditEntity toAudit(PaymentRequest request, String rawPayload) {
        PaymentAuditEntity entity = new PaymentAuditEntity();
        entity.paymentId = request.paymentId();
        entity.userHash = HashUtil.sha256Hex(request.userId());
        entity.amount = request.amount();
        entity.currency = normalize(request.currency());
        entity.channel = normalize(request.channel());
        entity.country = normalize(request.country());
        entity.cardLast4 = maskLast4(request.cardNumber());
        entity.responseCode = safeTrim(request.responseCode());
        entity.status = mapStatus(request.responseCode());
        entity.createdAt = request.createdAt();
        entity.processedAt = OffsetDateTime.now(ZoneOffset.UTC);
        entity.fee = calculateFee(request.amount());
        entity.netAmount = entity.amount.subtract(entity.fee).setScale(2, RoundingMode.HALF_UP);
        entity.rawPayload = trimPayload(rawPayload);
        return entity;
    }

    public OutboxEventEntity toOutbox(PaymentAuditEntity audit) {
        OutboxEventEntity outbox = new OutboxEventEntity();
        outbox.id = UUID.randomUUID();
        outbox.aggregateId = audit.paymentId;
        outbox.payload = null;
        outbox.status = OutboxStatus.READY;
        outbox.retryCount = 0;
        outbox.nextAttemptAt = OffsetDateTime.now(ZoneOffset.UTC);
        outbox.createdAt = outbox.nextAttemptAt;
        outbox.updatedAt = outbox.nextAttemptAt;
        return outbox;
    }

    public PaymentProcessedEvent toProcessedEvent(PaymentAuditEntity audit) {
        return new PaymentProcessedEvent(
                audit.paymentId,
                audit.userHash,
                audit.amount,
                audit.fee,
                audit.netAmount,
                audit.currency,
                audit.channel,
                audit.country,
                audit.status,
                audit.responseCode,
                audit.createdAt,
                audit.processedAt,
                audit.cardLast4
        );
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private String maskLast4(String cardNumber) {
        if (cardNumber == null) {
            return null;
        }
        String digits = cardNumber.replaceAll("[^0-9]", "");
        if (digits.length() <= 4) {
            return digits;
        }
        return digits.substring(digits.length() - 4);
    }

    private PaymentStatus mapStatus(String responseCode) {
        String code = safeTrim(responseCode);
        if ("20".equals(code)) {
            return PaymentStatus.SUCCESS;
        }
        return PaymentStatus.FAILED;
    }

    private BigDecimal calculateFee(BigDecimal amount) {
        return amount.multiply(MDR).setScale(2, RoundingMode.HALF_UP);
    }

    private String trimPayload(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.length() <= RAW_PAYLOAD_LIMIT) {
            return raw;
        }
        return raw.substring(0, RAW_PAYLOAD_LIMIT) + "...[truncated]";
    }

    private String safeTrim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
