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
                    String subscriptionId = Json.subscriptionIdFrom(array[1]);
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
                    if (!(array[2] instanceof Boolean success)) {
                        throw new IllegalArgumentException("Expected OK success to be a boolean");
                    }
                    String message = String.valueOf(array[3]);

                    yield response.setOk(OkResponse.newBuilder()
                                    .setEventId(ByteString.fromHex(eventId))
                                    .setSuccess(success)
                                    .setMessage(message)
                                    .setParams(paramsFrom(array, 4))
                                    .build())
                            .build();
                }
                // ["EOSE", <subscription_id>]
                case EOSE -> {
                    if (array.length < 2) {
                        throw new IllegalArgumentException("Could not parse passed arg");
                    }
                    String subscriptionId = Json.subscriptionIdFrom(array[1]);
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
                    String subscriptionId = Json.subscriptionIdFrom(array[1]);
                    String message = String.valueOf(array[2]);
                    yield response.setClosed(ClosedResponse.newBuilder()
                                    .setSubscriptionId(subscriptionId)
                                    .setMessage(message)
                                    .setParams(paramsFrom(array, 3))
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
                    String subscriptionId = Json.subscriptionIdFrom(array[1]);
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

    /**
     * Returns the optional {@code params} of an {@code OK} or {@code CLOSED} message, or an empty
     * string if absent. NIP-01 defines it as a stringified value; other values are converted.
     */
    private static String paramsFrom(Object[] array, int index) {
        if (array.length <= index || array[index] == null) {
            return "";
        }
        return String.valueOf(array[index]);
    }

    private static CountResult countFromMap(Map<String, Object> map, CountResult.Builder builder) {
        Descriptors.Descriptor descriptor = builder.getDescriptorForType();
        Descriptors.FieldDescriptor countField = descriptor.findFieldByNumber(CountResult.COUNT_FIELD_NUMBER);
        Descriptors.FieldDescriptor approximateField = descriptor.findFieldByNumber(CountResult.APPROXIMATE_FIELD_NUMBER);
        Descriptors.FieldDescriptor hllField = descriptor.findFieldByNumber(CountResult.HLL_FIELD_NUMBER);

        Object count = map.get(countField.getJsonName());
        if (count == null) {
            throw new IllegalArgumentException("Missing property '%s'".formatted(countField.getJsonName()));
        }

        Object hll = map.get(hllField.getJsonName());
        if (hll != null) {
            builder.setHll(ByteString.fromHex(String.valueOf(hll)));
        }

        return builder
                .setCount(Json.parseUnsignedLong(count, countField.getJsonName()))
                .setApproximate(Boolean.parseBoolean(String.valueOf(map.getOrDefault(approximateField.getJsonName(), false))))
                .build();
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
