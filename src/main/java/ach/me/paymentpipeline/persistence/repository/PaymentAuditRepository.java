package ach.me.paymentpipeline.persistence.repository;

import ach.me.paymentpipeline.persistence.entity.PaymentAuditEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class PaymentAuditRepository implements PanacheRepositoryBase<PaymentAuditEntity, String> {
}
