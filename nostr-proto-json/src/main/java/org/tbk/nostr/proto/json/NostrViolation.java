package org.tbk.nostr.proto.json;

/**
 * A violation reported by a {@link NostrValidator}.
 *
 * <p>Custom validators create violations directly, e.g.
 * {@code new NostrViolation("Too many filters", "filters", "REQ", subscriptionId, null)}.
 *
 * <p>The path names the offending value within the validated value, using the property names of
 * NIP-01, e.g. {@code subscription_id}, {@code filters[0].ids[1]}, {@code event.sig} or, for an
 * event validated on its own, {@code sig}. Indices refer to the validated value, i.e. to the
 * message as read. It is {@code null} if the violation concerns the value as a whole.
 *
 * <p>The context values (type, subscription id and event id) are taken from the validated value
 * and are not bounded in length.
 *
 * @param message        a short message that is safe to send back to a client
 * @param path           the path of the offending value, or {@code null} if the violation concerns the whole value
 * @param type           the message type (e.g. {@code REQ}), or {@code null} if an event was validated on its own
 * @param subscriptionId the subscription id of the message, or {@code null} if it has none
 * @param eventId        the event id as lowercase hex, or {@code null} if there is no event
 */
public record NostrViolation(String message, String path, String type, String subscriptionId, String eventId) {

    /**
     * Creates a violation without a path.
     *
     * @param message        a short message that is safe to send back to a client
     * @param type           the message type (e.g. {@code REQ}), or {@code null}
     * @param subscriptionId the subscription id of the message, or {@code null}
     * @param eventId        the event id as lowercase hex, or {@code null}
     */
    public NostrViolation(String message, String type, String subscriptionId, String eventId) {
        this(message, null, type, subscriptionId, eventId);
    }

    /**
     * Returns an exception for this violation, carrying its context.
     *
     * @return the exception
     */
    public InvalidMessageException toException() {
        return new InvalidMessageException(message, type, subscriptionId, eventId, null);
    }
}
