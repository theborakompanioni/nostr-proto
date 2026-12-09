package org.tbk.nostr.proto.json;

import com.google.protobuf.Descriptors.FieldDescriptor;
import org.tbk.nostr.proto.Birthday;
import org.tbk.nostr.proto.ProfileMetadata;
import tools.jackson.jr.ob.JSONComposer;
import tools.jackson.jr.ob.comp.ObjectComposer;

import java.util.Map;

import static org.tbk.nostr.proto.json.Json.json;

/**
 * Reads and writes profile metadata, the content of a kind {@code 0} event (NIP-01, NIP-05, NIP-24).
 *
 * <p>Unlike messages, metadata is free-form user content and read leniently.
 */
final class JsonProfileMetadata {

    private JsonProfileMetadata() {
        throw new UnsupportedOperationException();
    }

    static ProfileMetadata fromJson(String val, ProfileMetadata.Builder metadata) {
        return metadataFromMap(Json.mapFrom(val, "profile metadata"), metadata);
    }

    static String toJson(ProfileMetadata val) {
        ObjectComposer<JSONComposer<String>> builder = json
                .composeString()
                .startObject();

        Map<FieldDescriptor, Object> allFields = val.getAllFields();
        for (Map.Entry<FieldDescriptor, Object> entry : allFields.entrySet()) {
            if (entry.getValue() instanceof Birthday birthday) {
                ObjectComposer<ObjectComposer<JSONComposer<String>>> birthdayObject =
                        builder.startObjectProperty(entry.getKey().getJsonName());
                // the parts are uint32, written unsigned like the other unsigned numbers
                birthday.getAllFields().forEach((field, value) ->
                        birthdayObject.put(field.getJsonName(), Integer.toUnsignedLong((Integer) value)));
                birthdayObject.end();
            } else {
                builder.putObject(entry.getKey().getJsonName(), entry.getValue());
            }
        }
        return builder.end().finish();
    }

    private static ProfileMetadata metadataFromMap(Map<String, Object> map, ProfileMetadata.Builder builder) {
        for (FieldDescriptor field : builder.getDescriptorForType().getFields()) {
            Object value = map.get(field.getJsonName());
            // metadata is free-form user content: a missing, null or mistyped property
            // keeps the current value on the builder instead of failing the whole profile
            if (field.getJavaType() == FieldDescriptor.JavaType.MESSAGE) {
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

    private static boolean hasMetadataValueType(FieldDescriptor field, Object value) {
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
        for (FieldDescriptor field : Birthday.getDescriptor().getFields()) {
            if (map.get(field.getJsonName()) instanceof Integer value && value >= 0) {
                birthday.setField(field, value);
            }
        }
        return birthday.build();
    }
}
