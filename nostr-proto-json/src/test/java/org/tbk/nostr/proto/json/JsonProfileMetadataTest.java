package org.tbk.nostr.proto.json;

import com.google.protobuf.Descriptors.FieldDescriptor;
import com.google.protobuf.Message;
import org.junit.jupiter.api.Test;
import org.tbk.nostr.proto.Birthday;
import org.tbk.nostr.proto.ProfileMetadata;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Guards {@link JsonProfileMetadata} against fields added to {@link ProfileMetadata} or
 * {@link Birthday} that it cannot read or write.
 */
class JsonProfileMetadataTest {

    @Test
    void itShouldSupportTheTypesOfAllMetadataFields() {
        for (FieldDescriptor field : ProfileMetadata.getDescriptor().getFields()) {
            boolean supported = switch (field.getJavaType()) {
                case STRING, BOOLEAN -> true;
                case MESSAGE -> field.getMessageType().equals(Birthday.getDescriptor());
                default -> false;
            };
            assertThat(field.getFullName(), supported, is(true));
        }
        for (FieldDescriptor field : Birthday.getDescriptor().getFields()) {
            assertThat(field.getFullName(), field.getType(), is(FieldDescriptor.Type.UINT32));
            assertThat(field.getFullName(), field.hasPresence(), is(true));
        }
    }

    @Test
    void itShouldWriteAndReadAllMetadataFields() {
        ProfileMetadata metadata = withAllFields(ProfileMetadata.newBuilder());

        String json = JsonProfileMetadata.toJson(metadata);

        assertThat(JsonProfileMetadata.fromJson(json, ProfileMetadata.newBuilder()), is(metadata));
    }

    private static <T extends Message> T withAllFields(Message.Builder builder) {
        for (FieldDescriptor field : builder.getDescriptorForType().getFields()) {
            switch (field.getJavaType()) {
                case STRING -> builder.setField(field, field.getName());
                case BOOLEAN -> builder.setField(field, true);
                case INT -> builder.setField(field, field.getNumber());
                case MESSAGE -> builder.setField(field, withAllFields(builder.newBuilderForField(field)));
                default -> throw new IllegalStateException("Unsupported type: " + field.getJavaType());
            }
        }
        @SuppressWarnings("unchecked")
        T message = (T) builder.build();
        return message;
    }
}
