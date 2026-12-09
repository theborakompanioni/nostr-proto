package org.tbk.nostr.proto.json;

/**
 * A violation reported by a {@link NostrValidator}.
 *
 * <p>Custom validators create violations directly, e.g.
 * {@code new NostrViolation("Too many filters", "REQ", subscriptionId, null)}.
 *
 * <p>The context values (type, subscription id and event id) are taken from the validated value
 * and are not bounded in length.
 *
 * @param message        a short message that is safe to send back to a client
 * @param type           the message type (e.g. {@code REQ}), or {@code null} if an event was validated on its own
 * @param subscriptionId the subscription id of the message, or {@code null} if it has none
 * @param eventId        the event id as lowercase hex, or {@code null} if there is no event
 */
public record NostrViolation(String message, String type, String subscriptionId, String eventId) {

    /**
     * Returns an exception for this violation, carrying its context.
     *
     * @return the exception
     */
    public InvalidMessageException toException() {
        return new InvalidMessageException(message, type, subscriptionId, eventId, null);
    }
}
