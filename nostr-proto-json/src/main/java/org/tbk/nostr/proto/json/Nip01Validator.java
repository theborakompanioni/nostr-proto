package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.Filter;
import org.tbk.nostr.proto.IdList;
import org.tbk.nostr.proto.Request;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Checks requests and events against the constraints of NIP-01 that {@link JsonReader} does not
 * check, because it only checks the structure of a message.
 *
 * <p>Validation is opt-in: a relay validates what it reads, while a test client can build and
 * send invalid messages. Checked are:
 * <ul>
 *   <li>subscription ids are 1 to 64 characters long</li>
 *   <li>{@code ids} and {@code authors} of filters are 32 bytes</li>
 *   <li>{@code kinds} of filters and the {@code kind} of events are between 0 and 65535</li>
 *   <li>the {@code id} and {@code pubkey} of events are 32 bytes, the {@code sig} is 64 bytes</li>
 * </ul>
 *
 * <p>Values of tag filters (e.g. {@code #e} and {@code #p}) are not checked, as accepting them is
 * a matter of relay policy; neither are signatures.
 *
 * <pre>{@code
 * Request request = JsonReader.fromJson(json, Request.newBuilder());
 * List<Nip01Validator.Violation> violations = Nip01Validator.validate(request);
 * if (!violations.isEmpty()) {
 *     throw violations.getFirst().toException();
 * }
 * }</pre>
 *
 * @see <a href="https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/01.md">NIP-01</a>
 */
public final class Nip01Validator {

    private static final int MAX_SUBSCRIPTION_ID_LENGTH = 64;
    private static final int ID_LENGTH = 32;
    private static final int SIG_LENGTH = 64;
    private static final long MAX_KIND = 65535;

    private Nip01Validator() {
        throw new UnsupportedOperationException();
    }

    /**
     * A violation of NIP-01.
     *
     * @param message        a short message that is safe to send back to a client
     * @param type           the message type (e.g. {@code REQ}), or {@code null} if an event was validated on its own
     * @param subscriptionId the subscription id of the message, or {@code null} if it has none
     * @param eventId        the event id as lowercase hex, or {@code null} if there is no event
     */
    public record Violation(String message, String type, String subscriptionId, String eventId) {

        /**
         * Returns an exception for this violation, carrying its context.
         *
         * @return the exception
         */
        public InvalidMessageException toException() {
            return new InvalidMessageException(message, type, subscriptionId, eventId, null);
        }
    }

    /**
     * Validates a client message.
     *
     * @param request the message to validate
     * @return the violations, empty if the message is valid
     */
    public static List<Violation> validate(Request request) {
        List<Violation> violations = new ArrayList<>();
        switch (request.getKindCase()) {
            case EVENT -> validate(request.getEvent().getEvent(), "EVENT", violations);
            case AUTH -> validate(request.getAuth().getEvent(), "AUTH", violations);
            case REQ -> validate("REQ", request.getReq().getId(), request.getReq().getFiltersList(), violations);
            case COUNT -> validate("COUNT", request.getCount().getId(), request.getCount().getFiltersList(), violations);
            case CLOSE -> validate("CLOSE", request.getClose().getId(), List.of(), violations);
            case KIND_NOT_SET -> violations.add(new Violation("Missing message type", null, null, null));
        }
        return List.copyOf(violations);
    }

    /**
     * Validates an event; the signature is not verified.
     *
     * @param event the event to validate
     * @return the violations, empty if the event is valid
     */
    public static List<Violation> validate(Event event) {
        List<Violation> violations = new ArrayList<>();
        validate(event, null, violations);
        return List.copyOf(violations);
    }

    /**
     * Validates a client message and returns it if it is valid.
     *
     * @param request the message to validate
     * @return the given message
     * @throws InvalidMessageException for the first violation
     */
    public static Request requireValid(Request request) {
        List<Violation> violations = validate(request);
        if (!violations.isEmpty()) {
            throw violations.getFirst().toException();
        }
        return request;
    }

    /**
     * Validates an event and returns it if it is valid; the signature is not verified.
     *
     * @param event the event to validate
     * @return the given event
     * @throws InvalidMessageException for the first violation
     */
    public static Event requireValid(Event event) {
        List<Violation> violations = validate(event);
        if (!violations.isEmpty()) {
            throw violations.getFirst().toException();
        }
        return event;
    }

    private static void validate(Event event, String type, List<Violation> violations) {
        String eventId = event.getId().isEmpty() ? null : HexFormat.of().formatHex(event.getId().toByteArray());
        if (event.getId().size() != ID_LENGTH) {
            violations.add(new Violation("Expected event id to be 32 bytes", type, null, eventId));
        }
        if (event.getPubkey().size() != ID_LENGTH) {
            violations.add(new Violation("Expected event pubkey to be 32 bytes", type, null, eventId));
        }
        if (Integer.toUnsignedLong(event.getKind()) > MAX_KIND) {
            violations.add(new Violation("Expected event kind to be between 0 and 65535", type, null, eventId));
        }
        if (event.getSig().size() != SIG_LENGTH) {
            violations.add(new Violation("Expected event sig to be 64 bytes", type, null, eventId));
        }
    }

    private static void validate(String type, String subscriptionId, List<Filter> filters, List<Violation> violations) {
        if (subscriptionId.isEmpty() || subscriptionId.length() > MAX_SUBSCRIPTION_ID_LENGTH) {
            violations.add(new Violation("Expected subscription id to be 1 to 64 characters", type, subscriptionId, null));
        }
        for (int i = 0; i < filters.size(); i++) {
            Filter filter = filters.get(i);
            validateIds(filter.getIds(), "ids", i, type, subscriptionId, violations);
            validateIds(filter.getAuthors(), "authors", i, type, subscriptionId, violations);
            List<Integer> kinds = filter.getKinds().getValuesList();
            for (int j = 0; j < kinds.size(); j++) {
                if (Integer.toUnsignedLong(kinds.get(j)) > MAX_KIND) {
                    violations.add(new Violation("Expected 'kinds[%d]' of filter %d to be between 0 and 65535".formatted(j, i),
                            type, subscriptionId, null));
                }
            }
        }
    }

    private static void validateIds(IdList ids, String name, int filterIndex, String type, String subscriptionId,
                                    List<Violation> violations) {
        List<ByteString> values = ids.getValuesList();
        for (int j = 0; j < values.size(); j++) {
            if (values.get(j).size() != ID_LENGTH) {
                violations.add(new Violation("Expected '%s[%d]' of filter %d to be 32 bytes".formatted(name, j, filterIndex),
                        type, subscriptionId, null));
            }
        }
    }
}
