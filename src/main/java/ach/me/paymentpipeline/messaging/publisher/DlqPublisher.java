package ach.me.paymentpipeline.messaging.publisher;

import ach.me.paymentpipeline.messaging.model.DlqMessage;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.smallrye.reactive.messaging.MutinyEmitter;
import org.eclipse.microprofile.reactive.messaging.Channel;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

@ApplicationScoped
public class DlqPublisher {

    private static final Logger LOG = Logger.getLogger(DlqPublisher.class);

    @Inject
    ObjectMapper objectMapper;

    @Inject
    @Channel("payment-dlq")
    MutinyEmitter<String> dlqEmitter;

    public void publish(DlqMessage message) {
        try {
            String payload = objectMapper.writeValueAsString(message);
            dlqEmitter.send(payload).await().indefinitely();
        } catch (JsonProcessingException e) {
            LOG.errorf(e, "Failed to serialize DLQ message for reason %s", message.reason());
        } catch (Exception e) {
            LOG.errorf(e, "Failed to send DLQ message for reason %s", message.reason());
        }
    }
}
