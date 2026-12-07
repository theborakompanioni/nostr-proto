package org.tbk.jackson.datatype.nostr;

import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.json.JsonReader;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdDeserializer;

/**
 * Deserializes a {@link Request} from a NIP-01 client message.
 *
 * <p>Delegates to {@link JsonReader#fromJson(String, Request.Builder)}.
 *
 * @see RequestSerializer
 */
public class RequestDeserializer extends StdDeserializer<Request> {

    /**
     * Creates a deserializer for {@link Request}.
     */
    protected RequestDeserializer() {
        super(Request.class);
    }

    @Override
    public Request deserialize(JsonParser p, DeserializationContext ctxt) {
        return JsonReader.fromJson(p.readValueAsTree().toString(), Request.newBuilder());
    }
}
