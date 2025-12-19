package ach.me.paymentpipeline.api;

import org.eclipse.microprofile.reactive.messaging.Channel;
import org.jboss.logging.Logger;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.smallrye.reactive.messaging.MutinyEmitter;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

@ApplicationScoped
@Path("/api/payments")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class SamplePaymentResource {

    private static final Logger LOG = Logger.getLogger(SamplePaymentResource.class);

    @Inject
    @Channel("payment-raw-producer")
    MutinyEmitter<String> rawEmitter;

    @Inject
    ObjectMapper objectMapper;

    @POST
    @Path("/raw")
    public Response publishRaw(String payload) {
        try {
            rawEmitter.send(payload).await().indefinitely();
            Object body = parseOrRaw(payload);
            return Response.ok(new PublishResponse(true, "sent to payment-raw", body)).build();
        } catch (IllegalArgumentException e) {
            LOG.warn("Invalid payload for payment-raw", e);
            return Response.status(Status.BAD_REQUEST)
                    .entity(new ErrorResponse("invalid payload", e.getMessage()))
                    .build();
        } catch (RuntimeException e) {
            LOG.error("Failed to publish to payment-raw", e);
            return Response.serverError()
                    .entity(new ErrorResponse("failed to publish", e.getMessage()))
                    .build();
        }
    }

    private Object parseOrRaw(String payload) {
        try {
            JsonNode node = objectMapper.readTree(payload);
            return node;
        } catch (JsonProcessingException ignored) {
            return payload;
        }
    }

    public record PublishResponse(boolean success, String message, Object payload) {

    }

    public record ErrorResponse(String error, String detail) {

    }
}
