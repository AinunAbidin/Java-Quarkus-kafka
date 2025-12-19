package ach.me.paymentpipeline.messaging.model;

import ach.me.paymentpipeline.domain.model.DlqErrorReason;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DlqMessage(
        DlqErrorReason reason,
        String errorMessage,
        String rawPayload,
        KafkaMeta metadata
) {
    public record KafkaMeta(
            String topic,
            Integer partition,
            Long offset,
            String key
    ) {
    }
}
