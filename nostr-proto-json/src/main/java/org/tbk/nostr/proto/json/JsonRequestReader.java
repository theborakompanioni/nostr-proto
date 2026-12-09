package org.tbk.nostr.proto.json;

import org.tbk.nostr.proto.*;

import java.util.List;
import java.util.Map;

/**
 * Reads NIP-01 client messages from JSON.
 *
 * <p>Only the structure is checked; see {@link Nip01Validator} for the constraints of NIP-01.
 * Messages of other types are returned as {@link UnknownMessage}.
 */
final class JsonRequestReader {

    private JsonRequestReader() {
        throw new UnsupportedOperationException();
    }

    static Request fromJson(String val, Request.Builder request) {
        List<Object> message = Json.messageFrom(val);
        String type = Json.messageTypeFrom(message);
        try {
            Json.assertNoTrailingContent(val);
            return switch (type) {
                // ["EVENT", <event JSON as defined above>]
                case "EVENT" -> request.setEvent(EventRequest.newBuilder()
                                .setEvent(eventFrom(message)))
                        .build();
                // ["REQ", <subscription_id>, <filters1>, <filters2>, ...]
                case "REQ" -> request.setReq(ReqRequest.newBuilder()
                                .setId(subscriptionIdFrom(message))
                                .addAllFilters(filtersFrom(message)))
                        .build();
                // ["CLOSE", <subscription_id>]
                case "CLOSE" -> request.setClose(CloseRequest.newBuilder()
                                .setId(subscriptionIdFrom(message)))
                        .build();
                // ["COUNT", <subscription_id>, <filters1>, <filters2>, ...]
                case "COUNT" -> request.setCount(CountRequest.newBuilder()
                                .setId(subscriptionIdFrom(message))
                                .addAllFilters(filtersFrom(message)))
                        .build();
                // ["AUTH", <signed event JSON>]
                case "AUTH" -> request.setAuth(AuthRequest.newBuilder()
                                .setEvent(eventFrom(message)))
                        .build();
                // e.g. ["NEG-OPEN", ...] from NIP-77
                default -> request.setUnknown(Json.unknownMessage(type, val)).build();
            };
        } catch (InvalidMessageException e) {
            throw switch (type) {
                case "EVENT", "AUTH" -> e.withContext(type, null,
                        message.size() > 1 ? Json.eventIdOrNull(message.get(1)) : null);
                case "REQ", "CLOSE", "COUNT" -> e.withContext(type, Json.stringElementOrNull(message, 1), null);
                default -> e.withContext(type, null, null);
            };
        }
    }

    private static Event eventFrom(List<Object> message) {
        Map<String, Object> eventMap = Json.asJsonObject(Json.element(message, 1, "event"), "event");
        return Json.eventFromMap(eventMap, Event.newBuilder());
    }

    private static String subscriptionIdFrom(List<Object> message) {
        return Json.stringFrom(Json.element(message, 1, "subscription id"), "subscription id");
    }

    /**
     * Returns the filters of a {@code REQ} or {@code COUNT} message; there may be none.
     */
    private static List<Filter> filtersFrom(List<Object> message) {
        // equal filters are read once: equal JSON objects (in any key order, which the order of
        // tag filters follows) and objects that only differ in number notation (e.g. 1 and 1.0)
        return message.stream().skip(2)
                .map(it -> Json.asJsonObject(it, "filter"))
                .distinct()
                .map(it -> Json.filterFromMap(it, Filter.newBuilder()))
                .distinct()
                .toList();
    }
}
