package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.Filter;
import org.tbk.nostr.proto.IdList;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.Response;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Checks client messages, relay messages and events against the constraints of NIP-01 (and of
 * NIP-45 for {@code COUNT} messages) that {@link JsonReader} does not check, because it only
 * checks the structure of a message.
 *
 * <p>Validation is opt-in: a relay validates what it reads, while a test client can build and
 * send invalid messages. Checked are:
 * <ul>
 *   <li>subscription ids are 1 to 64 characters long</li>
 *   <li>{@code ids} and {@code authors} of filters are 32 bytes</li>
 *   <li>{@code kinds} of filters and the {@code kind} of events are between 0 and 65535</li>
 *   <li>the {@code id} and {@code pubkey} of events are 32 bytes, the {@code sig} is 64 bytes</li>
 *   <li>the event id of {@code OK} messages is 32 bytes</li>
 *   <li>the {@code hll} of {@code COUNT} messages, if present, is 256 bytes (NIP-45)</li>
 * </ul>
 *
 * <p>Messages of types this library does not model ({@link org.tbk.nostr.proto.UnknownMessage})
 * are not covered by NIP-01 and are not checked; add a custom rule to reject them if needed.
 *
 * <p>Values of tag filters (e.g. {@code #e} and {@code #p}) are not checked, as accepting them is
 * a matter of relay policy; neither are signatures.
 *
 * <p>The rules are available as {@link NostrValidator}s, which can be combined with additional
 * rules, e.g. relay policy:
 *
 * <pre>{@code
 * NostrValidator<Request> validator = Nip01Validator.requests().and(myRelayPolicy);
 *
 * List<NostrViolation> violations = validator.validate(request);
 * Request valid = validator.requireValid(request); // throws InvalidMessageException
 * }</pre>
 *
 * @see NostrValidator
 * @see <a href="https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/01.md">NIP-01</a>
 */
public final class Nip01Validator {

    private static final int MAX_SUBSCRIPTION_ID_LENGTH = 64;
    private static final int ID_LENGTH = 32;
    private static final int SIG_LENGTH = 64;
    private static final long MAX_KIND = 65535;
    private static final int HLL_LENGTH = 256;

    private static final NostrValidator<Request> REQUESTS = Nip01Validator::validateRequest;
    private static final NostrValidator<Response> RESPONSES = Nip01Validator::validateResponse;
    private static final NostrValidator<Event> EVENTS = event -> validateEvent(event, "", null, null);

    private Nip01Validator() {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the NIP-01 rules for client messages, including the rules for the events of
     * {@code EVENT} and {@code AUTH} messages.
     *
     * @return the validator
     */
    public static NostrValidator<Request> requests() {
        return REQUESTS;
    }

    /**
     * Returns the NIP-01 rules for relay messages, including the rules for the events of
     * {@code EVENT} messages.
     *
     * @return the validator
     */
    public static NostrValidator<Response> responses() {
        return RESPONSES;
    }

    /**
     * Returns the NIP-01 rules for events; the signature is not verified.
     *
     * @return the validator
     */
    public static NostrValidator<Event> events() {
        return EVENTS;
    }

    /**
     * Validates a client message; shortcut for {@code requests().validate(request)}.
     *
     * @param request the message to validate
     * @return the violations, empty if the message is valid
     */
    public static List<NostrViolation> validate(Request request) {
        return REQUESTS.validate(request);
    }

    /**
     * Validates a relay message; shortcut for {@code responses().validate(response)}.
     *
     * @param response the message to validate
     * @return the violations, empty if the message is valid
     */
    public static List<NostrViolation> validate(Response response) {
        return RESPONSES.validate(response);
    }

    /**
     * Validates an event; shortcut for {@code events().validate(event)}.
     *
     * @param event the event to validate
     * @return the violations, empty if the event is valid
     */
    public static List<NostrViolation> validate(Event event) {
        return EVENTS.validate(event);
    }

    /**
     * Validates a client message and returns it if it is valid; shortcut for
     * {@code requests().requireValid(request)}.
     *
     * @param request the message to validate
     * @return the given message
     * @throws InvalidMessageException for the first violation
     */
    public static Request requireValid(Request request) {
        return REQUESTS.requireValid(request);
    }

    /**
     * Validates a relay message and returns it if it is valid; shortcut for
     * {@code responses().requireValid(response)}.
     *
     * @param response the message to validate
     * @return the given message
     * @throws InvalidMessageException for the first violation
     */
    public static Response requireValid(Response response) {
        return RESPONSES.requireValid(response);
    }

    /**
     * Validates an event and returns it if it is valid; shortcut for
     * {@code events().requireValid(event)}.
     *
     * @param event the event to validate
     * @return the given event
     * @throws InvalidMessageException for the first violation
     */
    public static Event requireValid(Event event) {
        return EVENTS.requireValid(event);
    }

    private static List<NostrViolation> validateRequest(Request request) {
        return switch (request.getKindCase()) {
            case EVENT -> validateEvent(request.getEvent().getEvent(), "event.", "EVENT", null);
            case AUTH -> validateEvent(request.getAuth().getEvent(), "event.", "AUTH", null);
            case REQ -> validateSubscription("REQ", request.getReq().getId(), request.getReq().getFiltersList());
            case COUNT -> validateSubscription("COUNT", request.getCount().getId(), request.getCount().getFiltersList());
            case CLOSE -> validateSubscription("CLOSE", request.getClose().getId(), List.of());
            case UNKNOWN -> List.of();
            case KIND_NOT_SET -> List.of(new NostrViolation("Missing message type", null, null, null, null));
        };
    }

    private static List<NostrViolation> validateResponse(Response response) {
        return switch (response.getKindCase()) {
            case EVENT -> {
                String subscriptionId = response.getEvent().getSubscriptionId();
                Event event = response.getEvent().getEvent();
                List<NostrViolation> violations = new ArrayList<>(2);
                if (!isValidSubscriptionId(subscriptionId)) {
                    violations.add(invalidSubscriptionId("EVENT", subscriptionId, hexOrNull(event.getId())));
                }
                violations.addAll(validateEvent(event, "event.", "EVENT", subscriptionId));
                yield List.copyOf(violations);
            }
            case OK -> response.getOk().getEventId().size() == ID_LENGTH
                    ? List.of()
                    : List.of(new NostrViolation("Expected event id to be 32 bytes", "event_id", "OK", null, hexOrNull(response.getOk().getEventId())));
            case EOSE -> validateSubscription("EOSE", response.getEose().getSubscriptionId(), List.of());
            case CLOSED -> validateSubscription("CLOSED", response.getClosed().getSubscriptionId(), List.of());
            case COUNT -> {
                String subscriptionId = response.getCount().getSubscriptionId();
                ByteString hll = response.getCount().getResult().getHll();
                List<NostrViolation> violations = validateSubscription("COUNT", subscriptionId, List.of());
                // NIP-45: hll is optional, and has 256 registers of one byte each
                if (!hll.isEmpty() && hll.size() != HLL_LENGTH) {
                    violations = new ArrayList<>(violations);
                    violations.add(new NostrViolation("Expected hll to be 256 bytes", "result.hll", "COUNT", subscriptionId, null));
                }
                yield List.copyOf(violations);
            }
            case NOTICE, AUTH, UNKNOWN -> List.of();
            case KIND_NOT_SET -> List.of(new NostrViolation("Missing message type", null, null, null, null));
        };
    }

    private static String hexOrNull(ByteString bytes) {
        return bytes.isEmpty() ? null : HexFormat.of().formatHex(bytes.toByteArray());
    }

    /**
     * Validates an event; {@code pathPrefix} is prepended to the property names, e.g. {@code event.}.
     */
    private static List<NostrViolation> validateEvent(Event event, String pathPrefix, String type, String subscriptionId) {
        if (event.getId().size() == ID_LENGTH && event.getPubkey().size() == ID_LENGTH
                && Integer.toUnsignedLong(event.getKind()) <= MAX_KIND && event.getSig().size() == SIG_LENGTH) {
            // valid, which is the common case: the event id is only formatted for violations
            return List.of();
        }
        List<NostrViolation> violations = new ArrayList<>();
        String eventId = hexOrNull(event.getId());
        if (event.getId().size() != ID_LENGTH) {
            violations.add(new NostrViolation("Expected event id to be 32 bytes", pathPrefix + "id", type, subscriptionId, eventId));
        }
        if (event.getPubkey().size() != ID_LENGTH) {
            violations.add(new NostrViolation("Expected event pubkey to be 32 bytes", pathPrefix + "pubkey", type, subscriptionId, eventId));
        }
        if (Integer.toUnsignedLong(event.getKind()) > MAX_KIND) {
            violations.add(new NostrViolation("Expected event kind to be between 0 and 65535", pathPrefix + "kind", type, subscriptionId, eventId));
        }
        if (event.getSig().size() != SIG_LENGTH) {
            violations.add(new NostrViolation("Expected event sig to be 64 bytes", pathPrefix + "sig", type, subscriptionId, eventId));
        }
        return List.copyOf(violations);
    }

    private static List<NostrViolation> validateSubscription(String type, String subscriptionId, List<Filter> filters) {
        List<NostrViolation> violations = new ArrayList<>();
        if (!isValidSubscriptionId(subscriptionId)) {
            violations.add(invalidSubscriptionId(type, subscriptionId, null));
        }
        for (int i = 0; i < filters.size(); i++) {
            Filter filter = filters.get(i);
            validateIds(filter.getIds(), "ids", i, type, subscriptionId, violations);
            validateIds(filter.getAuthors(), "authors", i, type, subscriptionId, violations);
            List<Integer> kinds = filter.getKinds().getValuesList();
            for (int j = 0; j < kinds.size(); j++) {
                if (Integer.toUnsignedLong(kinds.get(j)) > MAX_KIND) {
                    violations.add(new NostrViolation("Expected 'kinds[%d]' of filter %d to be between 0 and 65535".formatted(j, i),
                            "filters[%d].kinds[%d]".formatted(i, j), type, subscriptionId, null));
                }
            }
        }
        return List.copyOf(violations);
    }

    private static boolean isValidSubscriptionId(String subscriptionId) {
        return !subscriptionId.isEmpty() && subscriptionId.length() <= MAX_SUBSCRIPTION_ID_LENGTH;
    }

    private static NostrViolation invalidSubscriptionId(String type, String subscriptionId, String eventId) {
        return new NostrViolation("Expected subscription id to be 1 to 64 characters", "subscription_id", type,
                subscriptionId, eventId);
    }

    private static void validateIds(IdList ids, String name, int filterIndex, String type, String subscriptionId,
                                    List<NostrViolation> violations) {
        List<ByteString> values = ids.getValuesList();
        for (int j = 0; j < values.size(); j++) {
            if (values.get(j).size() != ID_LENGTH) {
                violations.add(new NostrViolation("Expected '%s[%d]' of filter %d to be 32 bytes".formatted(name, j, filterIndex),
                        "filters[%d].%s[%d]".formatted(filterIndex, name, j), type, subscriptionId, null));
            }
        }
    }
}
