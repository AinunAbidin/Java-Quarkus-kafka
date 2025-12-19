package ach.me.paymentpipeline.persistence.entity;

import ach.me.paymentpipeline.domain.model.PaymentStatus;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "payment_audit")
public class PaymentAuditEntity extends PanacheEntityBase {

    @Id
    @Column(name = "payment_id", nullable = false, length = 64)
    public String paymentId;

    @Column(name = "user_hash", nullable = false, length = 128)
    public String userHash;

    @Column(name = "amount", precision = 18, scale = 2, nullable = false)
    public BigDecimal amount;

    @Column(name = "fee", precision = 18, scale = 2, nullable = false)
    public BigDecimal fee;

    @Column(name = "net_amount", precision = 18, scale = 2, nullable = false)
    public BigDecimal netAmount;

    @Column(name = "currency", length = 12, nullable = false)
    public String currency;

    @Column(name = "channel", length = 64)
    public String channel;

    @Column(name = "country", length = 64)
    public String country;

    @Column(name = "card_last4", length = 8)
    public String cardLast4;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    public PaymentStatus status;

    @Column(name = "response_code", length = 16)
    public String responseCode;

    @Column(name = "created_at", nullable = false)
    public OffsetDateTime createdAt;

    @Column(name = "processed_at", nullable = false)
    public OffsetDateTime processedAt;

    @Column(name = "updated_at", nullable = false)
    public OffsetDateTime updatedAt;

    @Column(name = "raw_payload", columnDefinition = "text")
    public String rawPayload;

    @PrePersist
    public void prePersist() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (processedAt == null) {
            processedAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
