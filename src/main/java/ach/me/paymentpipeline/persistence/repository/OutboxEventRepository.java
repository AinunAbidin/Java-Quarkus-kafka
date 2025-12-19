package ach.me.paymentpipeline.persistence.repository;

import ach.me.paymentpipeline.persistence.entity.OutboxEventEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class OutboxEventRepository implements PanacheRepositoryBase<OutboxEventEntity, UUID> {

    public List<OutboxEventEntity> lockReadyForPublish(int limit, OffsetDateTime now) {
        EntityManager em = getEntityManager();
        String sql = """
                select * from outbox_events
                where status = 'READY' and next_attempt_at <= :now
                order by created_at
                for update skip locked
                limit :limit
                """;
        return em.createNativeQuery(sql, OutboxEventEntity.class)
                .setParameter("now", Timestamp.from(now.toInstant()))
                .setParameter("limit", limit)
                .getResultList();
    }
}
