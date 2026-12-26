package org.tbk.nostr.proto.json;

import java.io.Serial;
import java.util.Optional;

/**
 * Thrown when a message cannot be read because its structure does not match the model, or when it
 * violates a rule of a {@link NostrValidator}.
 *
 * <p>The message is short and contains no input, so it is safe to send
 * back to a client. Where it could be read, the exception carries the message type as sent, the
 * subscription id (if the message type has one) and the event id; what to do with them is up to
 * the caller. Unlike the message, these values are untrusted input of any length (e.g. a
 * subscription id longer than 64 characters), so callers should bound them before logging or
 * sending them.
 *
 * <pre>{@code
 * try {
 *     Request request = JsonReader.fromJson(json, Request.newBuilder());
 * } catch (InvalidMessageException e) {
 *     String reason = e.getMessage();
 *     Optional<String> subscriptionId = e.getSubscriptionId();
 * }
 * }</pre>
 *
 * @see JsonReader
 * @see NostrValidator
 */
public final class InvalidMessageException extends IllegalArgumentException {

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
     * @param eventId        the event id, or {@code null}; ignored unless a 64-character lowercase hex string
     * @param cause          the cause, or {@code null}
     */
    public InvalidMessageException(String message, String type, String subscriptionId, String eventId, Throwable cause) {
        super(message, cause);
        this.type = type;
        this.subscriptionId = subscriptionId;
        this.eventId = Json.idOrNull(eventId);
    }

    /**
     * Returns the message type as sent, e.g. {@code REQ}, if it could be read; it may be a type
     * this library does not model.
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
     * Returns the event id, if the message has one and it is a 64-character lowercase hex string, so
     * that it can be sent back as it is (e.g. in an {@code OK} message).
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
