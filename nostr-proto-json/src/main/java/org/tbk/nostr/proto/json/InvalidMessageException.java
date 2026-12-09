package org.tbk.nostr.proto.json;

import java.io.Serial;
import java.util.Optional;

/**
 * Thrown when a message cannot be read because its structure does not match the model.
 *
 * <p>The message is short and safe to send back to a client (e.g. in a {@code NOTICE} or
 * {@code CLOSED} message); it does not echo arbitrary input. Where it could be read before the
 * error occurred, the exception carries the message type, the subscription id and the event id,
 * so a relay can reply with a matching {@code CLOSED} or {@code OK} message.
 *
 * <pre>{@code
 * try {
 *     Request request = JsonReader.fromJson(json, Request.newBuilder());
 * } catch (InvalidMessageException e) {
 *     e.getSubscriptionId().ifPresent(id -> ...); // reply with ["CLOSED", id, "invalid: " + e.getMessage()]
 * }
 * }</pre>
 *
 * @see JsonReader
 */
public class InvalidMessageException extends IllegalArgumentException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The message type, or {@code null}. */
    private final String type;
    /** The subscription id, or {@code null}. */
    private final String subscriptionId;
    /** The event id as lowercase hex, or {@code null}. */
    private final String eventId;

    /**
     * Creates an exception without context.
     *
     * @param message the client-safe error message
     */
    public InvalidMessageException(String message) {
        this(message, null, null, null, null);
    }

    /**
     * Creates an exception without context.
     *
     * @param message the client-safe error message
     * @param cause   the cause
     */
    public InvalidMessageException(String message, Throwable cause) {
        this(message, null, null, null, cause);
    }

    /**
     * Creates an exception.
     *
     * @param message        the client-safe error message
     * @param type           the message type (e.g. {@code REQ}), or {@code null}
     * @param subscriptionId the subscription id, or {@code null}
     * @param eventId        the event id as lowercase hex, or {@code null}
     * @param cause          the cause, or {@code null}
     */
    public InvalidMessageException(String message, String type, String subscriptionId, String eventId, Throwable cause) {
        super(message, cause);
        this.type = type;
        this.subscriptionId = subscriptionId;
        this.eventId = eventId;
    }

    /**
     * Returns the message type, e.g. {@code REQ}, if it is known.
     *
     * @return the message type
     */
    public Optional<String> getType() {
        return Optional.ofNullable(type);
    }

    /**
     * Returns the subscription id, if the message has one and it could be read.
     *
     * @return the subscription id
     */
    public Optional<String> getSubscriptionId() {
        return Optional.ofNullable(subscriptionId);
    }

    /**
     * Returns the event id as lowercase hex, if the message has one and it could be read.
     *
     * @return the event id
     */
    public Optional<String> getEventId() {
        return Optional.ofNullable(eventId);
    }

    /**
     * Returns a copy with the given context; context already present on this exception is kept.
     */
    InvalidMessageException withContext(String type, String subscriptionId, String eventId) {
        InvalidMessageException e = new InvalidMessageException(getMessage(),
                this.type != null ? this.type : type,
                this.subscriptionId != null ? this.subscriptionId : subscriptionId,
                this.eventId != null ? this.eventId : eventId,
                getCause());
        e.setStackTrace(getStackTrace());
        return e;
    }
}
