package ach.me.paymentpipeline.messaging.consumer;

import ach.me.paymentpipeline.domain.exception.DuplicatePaymentException;
import ach.me.paymentpipeline.domain.exception.PaymentValidationException;
import ach.me.paymentpipeline.domain.model.DlqErrorReason;
import ach.me.paymentpipeline.domain.model.PaymentRequest;
import ach.me.paymentpipeline.domain.service.PaymentParser;
import ach.me.paymentpipeline.domain.service.PaymentService;
import ach.me.paymentpipeline.messaging.model.DlqMessage;
import ach.me.paymentpipeline.messaging.publisher.DlqPublisher;
import io.smallrye.common.annotation.Blocking;
import io.smallrye.mutiny.Uni;
import io.smallrye.reactive.messaging.kafka.api.IncomingKafkaRecordMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.jboss.logging.Logger;

@ApplicationScoped
public class PaymentRawConsumer {

    private static final Logger LOG = Logger.getLogger(PaymentRawConsumer.class);
    private static final int RAW_LIMIT = 2000;

    @Inject
    PaymentParser paymentParser;

    @Inject
    PaymentService paymentService;

    @Inject
    DlqPublisher dlqPublisher;

    @Incoming("payment-raw")
    @Blocking
    public Uni<Void> consume(Message<String> message) {
        String payload = message.getPayload();
        IncomingKafkaRecordMetadata<String, String> metaData = message.getMetadata(IncomingKafkaRecordMetadata.class).orElse(null);
        DlqMessage.KafkaMeta meta = metaData == null
                ? new DlqMessage.KafkaMeta(null, null, null, null)
                : new DlqMessage.KafkaMeta(metaData.getTopic(), metaData.getPartition(), metaData.getOffset(), metaData.getKey());
        try {
            PaymentRequest request = paymentParser.parse(payload);
            paymentService.process(request, payload);
        } catch (PaymentValidationException e) {
            DlqErrorReason reason = e.getMessage().startsWith("Invalid JSON") ? DlqErrorReason.JSON_PARSE_ERROR : DlqErrorReason.VALIDATION_ERROR;
            dlqPublisher.publish(new DlqMessage(reason, e.getMessage(), trim(payload), meta));
            LOG.warnf("Validation failure sent to DLQ: %s", e.getMessage());
        } catch (DuplicatePaymentException e) {
            LOG.infof("Duplicate payment ignored: %s", e.getMessage());
        } catch (Exception e) {
            dlqPublisher.publish(new DlqMessage(DlqErrorReason.PROCESSING_ERROR, e.getMessage(), trim(payload), meta));
            LOG.errorf(e, "Processing failure, sent to DLQ");
        }
        return Uni.createFrom().completionStage(message::ack);
    }

    private String trim(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.length() <= RAW_LIMIT) {
            return raw;
        }
        return raw.substring(0, RAW_LIMIT) + "...[truncated]";
    }
}
