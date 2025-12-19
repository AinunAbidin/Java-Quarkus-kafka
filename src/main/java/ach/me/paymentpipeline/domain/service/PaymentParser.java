package ach.me.paymentpipeline.domain.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import ach.me.paymentpipeline.domain.exception.PaymentValidationException;
import ach.me.paymentpipeline.domain.model.PaymentRequest;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class PaymentParser {

    @Inject
    ObjectMapper objectMapper;

    public PaymentRequest parse(String payload) {
        JsonNode root = parseJson(payload);
        BigDecimal amount = parseAmount(root.get("amount"));
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentValidationException("amount must be > 0");
        }
        OffsetDateTime createdAt = parseDate(requiredText(root, "createdAt"));
        return new PaymentRequest(
                requiredText(root, "paymentId"),
                requiredText(root, "userId"),
                requiredText(root, "currency"),
                amount,
                optionalText(root, "cardNumber"),
                optionalText(root, "channel"),
                optionalText(root, "country"),
                optionalText(root, "responseCode"),
                createdAt
        );
    }

    private JsonNode parseJson(String payload) {
        try {
            return objectMapper.readTree(payload);
        } catch (IOException e) {
            throw new PaymentValidationException("Invalid JSON payload: " + e.getMessage());
        }
    }

    private String requiredText(JsonNode node, String field) {
        String value = optionalText(node, field);
        if (value == null || value.isBlank()) {
            throw new PaymentValidationException(field + " is required");
        }
        return value;
    }

    private String optionalText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.asText().trim();
    }

    private BigDecimal parseAmount(JsonNode amountNode) {
        if (amountNode == null || amountNode.isNull()) {
            return null;
        }
        if (amountNode.isNumber()) {
            return amountNode.decimalValue();
        }
        String raw = amountNode.asText();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new PaymentValidationException("amount is not numeric");
        }
    }

    private OffsetDateTime parseDate(String value) {
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException e) {
            throw new PaymentValidationException("createdAt must be ISO");
        }
    }
}
