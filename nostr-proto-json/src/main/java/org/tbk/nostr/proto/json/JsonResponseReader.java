package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import com.google.protobuf.Descriptors;
import org.tbk.nostr.proto.*;

import java.util.Map;

/**
 * Reads NIP-01 relay messages from JSON.
 */
final class JsonResponseReader {

    private JsonResponseReader() {
        throw new UnsupportedOperationException();
    }

    static Response fromJson(String val, Response.Builder response) {
        Object[] array = Json.arrayFrom(val);
        if (array.length < 1) {
            throw new IllegalArgumentException("Could not parse passed arg");
        }
        if (array[0] instanceof String kindVal) {
            Response.KindCase kindCase = Response.KindCase.valueOf(kindVal);

            return switch (kindCase) {
                // ["EVENT", <subscription_id>, <event JSON as defined above>]
                case EVENT -> {
                    if (array.length < 3) {
                        throw new IllegalArgumentException("Could not parse passed arg");
                    }
                    String subscriptionId = String.valueOf(array[1]);
                    Map<String, Object> eventMap = Json.asJsonObject(array[2], "event");
                    yield response.setEvent(EventResponse.newBuilder()
                                    .setSubscriptionId(subscriptionId)
                                    .setEvent(Json.eventFromMap(eventMap, Event.newBuilder()))
                                    .build())
                            .build();
                }
                // ["OK", <event_id>, <true|false>, <message>]
                case OK -> {
                    if (array.length < 4) {
                        throw new IllegalArgumentException("Could not parse passed arg");
                    }

                    String eventId = String.valueOf(array[1]);
                    boolean success = Boolean.parseBoolean(String.valueOf(array[2]));
                    String message = String.valueOf(array[3]);

                    yield response.setOk(OkResponse.newBuilder()
                                    .setEventId(ByteString.fromHex(eventId))
                                    .setSuccess(success)
                                    .setMessage(message)
                                    .build())
                            .build();
                }
                // ["EOSE", <subscription_id>]
                case EOSE -> {
                    if (array.length < 2) {
                        throw new IllegalArgumentException("Could not parse passed arg");
                    }
                    String subscriptionId = String.valueOf(array[1]);
                    yield response.setEose(EoseResponse.newBuilder()
                                    .setSubscriptionId(subscriptionId)
                                    .build())
                            .build();
                }
                // ["CLOSED", <subscription_id>, <message>]
                case CLOSED -> {
                    if (array.length < 3) {
                        throw new IllegalArgumentException("Could not parse passed arg");
                    }
                    String subscriptionId = String.valueOf(array[1]);
                    String message = String.valueOf(array[2]);
                    yield response.setClosed(ClosedResponse.newBuilder()
                                    .setSubscriptionId(subscriptionId)
                                    .setMessage(message)
                                    .build())
                            .build();
                }
                // ["NOTICE", <message>]
                case NOTICE -> {
                    if (array.length < 2) {
                        throw new IllegalArgumentException("Could not parse passed arg");
                    }
                    String message = String.valueOf(array[1]);
                    yield response.setNotice(NoticeResponse.newBuilder()
                                    .setMessage(message)
                                    .build())
                            .build();
                }
                // ["COUNT", <subscription_id>, {"count": <integer>}]
                case COUNT -> {
                    if (array.length < 3) {
                        throw new IllegalArgumentException("Could not parse passed arg");
                    }
                    String subscriptionId = String.valueOf(array[1]);
                    Map<String, Object> countMap = Json.asJsonObject(array[2], "count result");
                    yield response.setCount(CountResponse.newBuilder()
                                    .setSubscriptionId(subscriptionId)
                                    .setResult(countFromMap(countMap, CountResult.newBuilder()))
                                    .build())
                            .build();
                }
                case AUTH -> {
                    if (array.length < 2) {
                        throw new IllegalArgumentException("Could not parse passed arg");
                    }
                    String challenge = String.valueOf(array[1]);
                    yield response.setAuth(AuthResponse.newBuilder()
                                    .setChallenge(challenge)
                                    .build())
                            .build();
                }
                case KIND_NOT_SET -> throw new IllegalArgumentException("Kind not set");
            };
        } else {
            throw new IllegalArgumentException("Could not parse passed arg");
        }
    }

    static ProfileMetadata fromJson(String val, ProfileMetadata.Builder metadata) {
        return metadataFromMap(Json.mapFrom(val), metadata);
    }

    private static CountResult countFromMap(Map<String, Object> map, CountResult.Builder builder) {
        Descriptors.Descriptor descriptor = builder.getDescriptorForType();
        Descriptors.FieldDescriptor countField = descriptor.findFieldByNumber(CountResult.COUNT_FIELD_NUMBER);
        Descriptors.FieldDescriptor approximateField = descriptor.findFieldByNumber(CountResult.APPROXIMATE_FIELD_NUMBER);

        Object count = map.get(countField.getJsonName());
        if (count == null) {
            throw new IllegalArgumentException("Missing property '%s'".formatted(countField.getJsonName()));
        }

        return builder
                .setCount(Long.parseLong(String.valueOf(count)))
                .setApproximate(Boolean.parseBoolean(String.valueOf(map.getOrDefault(approximateField.getJsonName(), false))))
                .build();
    }

    private static ProfileMetadata metadataFromMap(Map<String, Object> map, ProfileMetadata.Builder builder) {
        for (Descriptors.FieldDescriptor field : builder.getDescriptorForType().getFields()) {
            Object value = map.get(field.getJsonName());
            // a missing or null property keeps the current value on the builder
            if (value != null) {
                builder.setField(field, checkMetadataValueType(field, value));
            }
        }

        return builder.build();
    }

    private static Object checkMetadataValueType(Descriptors.FieldDescriptor field, Object value) {
        String expectedType = switch (field.getJavaType()) {
            case STRING -> value instanceof String ? null : "string";
            case BOOLEAN -> value instanceof Boolean ? null : "boolean";
            default -> throw new IllegalStateException("Unsupported metadata type: " + field.getJavaType());
        };
        if (expectedType != null) {
            throw new IllegalArgumentException("Expected property '%s' to be a %s"
                    .formatted(field.getJsonName(), expectedType));
        }
        return value;
    }
}
