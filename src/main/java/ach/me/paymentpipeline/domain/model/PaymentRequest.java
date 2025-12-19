package ach.me.paymentpipeline.domain.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PaymentRequest(
        String paymentId,
        String userId,
        String currency,
        BigDecimal amount,
        String cardNumber,
        String channel,
        String country,
        String responseCode,
        OffsetDateTime createdAt
) {
}
