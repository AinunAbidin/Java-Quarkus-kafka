package ach.me.paymentpipeline.messaging.publisher;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.jboss.logging.Logger;

import ach.me.paymentpipeline.domain.model.OutboxStatus;
import ach.me.paymentpipeline.persistence.entity.OutboxEventEntity;
import ach.me.paymentpipeline.persistence.repository.OutboxEventRepository;
import io.smallrye.reactive.messaging.MutinyEmitter;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class OutboxPublisher {

    private static final Logger LOG = Logger.getLogger(OutboxPublisher.class);

    @Inject
    OutboxEventRepository outboxEventRepository;

    @Inject
    @Channel("payment-processed")
    MutinyEmitter<String> processedEmitter;

    @ConfigProperty(name = "outbox.publisher.batch-size", defaultValue = "50")
    int batchSize;

    @ConfigProperty(name = "outbox.publisher.max-retries", defaultValue = "5")
    int maxRetries;

    @ConfigProperty(name = "outbox.publisher.base-backoff-seconds", defaultValue = "5")
    int baseBackoffSeconds;

    @SuppressWarnings("unused")
    @Transactional
    @io.quarkus.scheduler.Scheduled(every = "5s", concurrentExecution = io.quarkus.scheduler.Scheduled.ConcurrentExecution.SKIP)
    void publishReadyEvents() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<OutboxEventEntity> batch = outboxEventRepository.lockReadyForPublish(batchSize, now);
        if (batch.isEmpty()) {
            return;
        }

        for (OutboxEventEntity event : batch) {
            try {
                processedEmitter.send(event.payload).await().indefinitely();
                event.status = OutboxStatus.SENT;
                event.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
            } catch (Exception e) {
                handleFailure(event);
                LOG.warnf(e, "Failed to publish outbox event %s", event.id);
            }
        }
    }

    private void handleFailure(OutboxEventEntity event) {
        event.retryCount = event.retryCount + 1;
        if (event.retryCount > maxRetries) {
            event.status = OutboxStatus.DEAD;
            event.nextAttemptAt = OffsetDateTime.MAX;
        } else {
            long delaySeconds = (long) (baseBackoffSeconds * Math.pow(2, event.retryCount - 1));
            event.nextAttemptAt = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(delaySeconds);
            event.status = OutboxStatus.READY;
        }
        event.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
