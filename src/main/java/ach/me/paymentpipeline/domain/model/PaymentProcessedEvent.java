package ach.me.paymentpipeline.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentProcessedEvent(
        String paymentId,
        String userHash,
        BigDecimal amount,
        BigDecimal fee,
        BigDecimal netAmount,
        String currency,
        String channel,
        String country,
        PaymentStatus status,
        String responseCode,
        OffsetDateTime createdAt,
        OffsetDateTime processedAt,
        String cardLast4
) {
}
