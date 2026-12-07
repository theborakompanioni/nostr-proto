package org.tbk.jackson.datatype.nostr;

import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.json.JsonWriter;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdSerializer;

/**
 * Serializes a {@link Request} as a NIP-01 client message.
 *
 * <p>Delegates to {@link JsonWriter#toJson(Request)}.
 *
 * @see RequestDeserializer
 */
public class RequestSerializer extends StdSerializer<Request> {

    /**
     * Creates a serializer for {@link Request}.
     */
    protected RequestSerializer() {
        super(Request.class);
    }

    @Override
    public void serialize(Request value, JsonGenerator jsonGenerator, SerializationContext ctxt) throws JacksonException {
        jsonGenerator.writeRawValue(JsonWriter.toJson(value));
    }
}
