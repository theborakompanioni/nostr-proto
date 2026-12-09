package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import com.google.protobuf.Descriptors;
import org.tbk.nostr.proto.*;

import java.util.List;
import java.util.Map;

/**
 * Reads NIP-01 relay messages from JSON.
 *
 * <p>Only the structure is checked; see {@link Nip01Validator} for the constraints of NIP-01.
 * Messages of other types are returned as {@link UnknownMessage}.
 */
final class JsonResponseReader {

    private JsonResponseReader() {
        throw new UnsupportedOperationException();
    }

    static Response fromJson(String val, Response.Builder response) {
        List<Object> message = Json.messageFrom(val);
        String type = Json.messageTypeFrom(message);
        try {
            Json.assertNoTrailingContent(val);
            return switch (type) {
                // ["EVENT", <subscription_id>, <event JSON as defined above>]
                case "EVENT" -> {
                    String subscriptionId = subscriptionIdFrom(message);
                    Map<String, Object> eventMap = Json.asJsonObject(Json.element(message, 2, "event"), "event");
                    yield response.setEvent(EventResponse.newBuilder()
                                    .setSubscriptionId(subscriptionId)
                                    .setEvent(Json.eventFromMap(eventMap, Event.newBuilder())))
                            .build();
                }
                // ["OK", <event_id>, <true|false>, <message>]
                case "OK" -> {
                    ByteString eventId = Json.hexFrom(Json.element(message, 1, "event id"), "event id");
                    if (!(Json.element(message, 2, "OK success") instanceof Boolean success)) {
                        throw new InvalidMessageException("Expected OK success to be a boolean");
                    }
                    String text = Json.stringFrom(Json.element(message, 3, "message"), "message");
                    yield response.setOk(OkResponse.newBuilder()
                                    .setEventId(eventId)
                                    .setSuccess(success)
                                    .setMessage(text)
                                    .setParams(paramsFrom(message, 4)))
                            .build();
                }
                // ["EOSE", <subscription_id>]
                case "EOSE" -> response.setEose(EoseResponse.newBuilder()
                                .setSubscriptionId(subscriptionIdFrom(message)))
                        .build();
                // ["CLOSED", <subscription_id>, <message>]
                case "CLOSED" -> {
                    String subscriptionId = subscriptionIdFrom(message);
                    String text = Json.stringFrom(Json.element(message, 2, "message"), "message");
                    yield response.setClosed(ClosedResponse.newBuilder()
                                    .setSubscriptionId(subscriptionId)
                                    .setMessage(text)
                                    .setParams(paramsFrom(message, 3)))
                            .build();
                }
                // ["NOTICE", <message>]
                case "NOTICE" -> response.setNotice(NoticeResponse.newBuilder()
                                .setMessage(Json.stringFrom(Json.element(message, 1, "message"), "message")))
                        .build();
                // ["COUNT", <subscription_id>, {"count": <integer>}]
                case "COUNT" -> {
                    String subscriptionId = subscriptionIdFrom(message);
                    Map<String, Object> countMap = Json.asJsonObject(Json.element(message, 2, "count result"), "count result");
                    yield response.setCount(CountResponse.newBuilder()
                                    .setSubscriptionId(subscriptionId)
                                    .setResult(countFromMap(countMap, CountResult.newBuilder())))
                            .build();
                }
                // ["AUTH", <challenge-string>]
                case "AUTH" -> response.setAuth(AuthResponse.newBuilder()
                                .setChallenge(Json.stringFrom(Json.element(message, 1, "challenge"), "challenge")))
                        .build();
                // e.g. ["NEG-MSG", ...] from NIP-77
                default -> response.setUnknown(Json.unknownMessage(type, val)).build();
            };
        } catch (InvalidMessageException e) {
            throw switch (type) {
                case "EVENT" -> e.withContext(type, Json.stringElementOrNull(message, 1),
                        message.size() > 2 ? Json.eventIdOrNull(message.get(2)) : null);
                case "OK" -> e.withContext(type, null, message.size() > 1 ? Json.hexOrNull(message.get(1)) : null);
                case "EOSE", "CLOSED", "COUNT" -> e.withContext(type, Json.stringElementOrNull(message, 1), null);
                default -> e.withContext(type, null, null);
            };
        }
    }

    static ProfileMetadata fromJson(String val, ProfileMetadata.Builder metadata) {
        return metadataFromMap(Json.mapFrom(val, "profile metadata"), metadata);
    }

    private static String subscriptionIdFrom(List<Object> message) {
        return Json.stringFrom(Json.element(message, 1, "subscription id"), "subscription id");
    }

    /**
     * Returns the optional {@code params} of an {@code OK} or {@code CLOSED} message, or an empty
     * string if absent. NIP-01 defines it as a string; for compatibility, other values are kept as
     * their JSON text (see {@link Json#jsonTextOf(Object)}), the only conversion of the reader.
     */
    private static String paramsFrom(List<Object> message, int index) {
        Object value = message.size() > index ? message.get(index) : null;
        return switch (value) {
            case null -> "";
            case String s -> s;
            default -> Json.jsonTextOf(value);
        };
    }

    private static CountResult countFromMap(Map<String, Object> map, CountResult.Builder builder) {
        Descriptors.Descriptor descriptor = builder.getDescriptorForType();
        Descriptors.FieldDescriptor countField = descriptor.findFieldByNumber(CountResult.COUNT_FIELD_NUMBER);
        Descriptors.FieldDescriptor approximateField = descriptor.findFieldByNumber(CountResult.APPROXIMATE_FIELD_NUMBER);
        Descriptors.FieldDescriptor hllField = descriptor.findFieldByNumber(CountResult.HLL_FIELD_NUMBER);

        Object count = map.get(countField.getJsonName());
        if (count == null) {
            throw new InvalidMessageException("Missing property '%s'".formatted(countField.getJsonName()));
        }
        builder.setCount(Json.parseUnsignedLong(count, countField.getJsonName()));

        Object approximate = map.get(approximateField.getJsonName());
        if (approximate != null) {
            if (!(approximate instanceof Boolean value)) {
                throw new InvalidMessageException("Expected property '%s' to be a boolean".formatted(approximateField.getJsonName()));
            }
            builder.setApproximate(value);
        }

        Object hll = map.get(hllField.getJsonName());
        if (hll != null) {
            builder.setHll(Json.hexFrom(hll, "property '%s'".formatted(hllField.getJsonName())));
        }

        return builder.build();
    }

    private static ProfileMetadata metadataFromMap(Map<String, Object> map, ProfileMetadata.Builder builder) {
        for (Descriptors.FieldDescriptor field : builder.getDescriptorForType().getFields()) {
            Object value = map.get(field.getJsonName());
            // metadata is free-form user content: a missing, null or mistyped property
            // keeps the current value on the builder instead of failing the whole profile
            if (field.getJavaType() == Descriptors.FieldDescriptor.JavaType.MESSAGE) {
                if (!field.getMessageType().equals(Birthday.getDescriptor())) {
                    throw new IllegalStateException("Unsupported metadata type: " + field.getMessageType().getFullName());
                }
                if (value instanceof Map<?, ?> birthday) {
                    builder.setField(field, birthdayFromMap(birthday));
                }
            } else if (hasMetadataValueType(field, value)) {
                builder.setField(field, value);
            }
        }

        return builder.build();
    }

    private static boolean hasMetadataValueType(Descriptors.FieldDescriptor field, Object value) {
        return switch (field.getJavaType()) {
            case STRING -> value instanceof String;
            case BOOLEAN -> value instanceof Boolean;
            default -> throw new IllegalStateException("Unsupported metadata type: " + field.getJavaType());
        };
    }

    /**
     * Reads a NIP-24 birthday leniently: each part is optional, and parts that are not
     * non-negative integers are ignored.
     */
    private static Birthday birthdayFromMap(Map<?, ?> map) {
        Birthday.Builder birthday = Birthday.newBuilder();
        for (Descriptors.FieldDescriptor field : Birthday.getDescriptor().getFields()) {
            if (map.get(field.getJsonName()) instanceof Integer value && value >= 0) {
                birthday.setField(field, value);
            }
        }
        return birthday.build();
    }
}
