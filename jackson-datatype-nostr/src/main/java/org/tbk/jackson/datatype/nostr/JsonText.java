package org.tbk.jackson.datatype.nostr;

import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.ObjectWriteContext;
import tools.jackson.core.json.JsonFactory;

import java.io.StringWriter;

/**
 * Copies the current JSON value of a parser to a string, so that it can be read by
 * {@link org.tbk.nostr.proto.json.JsonReader}.
 *
 * <p>The tokens are copied instead of going through a tree: numbers keep their text as sent
 * (e.g. {@code 10.0000000000000001} is not rounded to {@code 10.0}, {@code 1E3} stays {@code 1E3})
 * and duplicate keys are kept, so that {@code JsonReader} accepts and rejects the same input as
 * when it is used directly. Whitespace and escapes of strings are not kept; the result is the
 * same JSON value, not the same text.
 */
final class JsonText {

    private static final JsonFactory FACTORY = JsonFactory.builder().build();

    private JsonText() {
        throw new UnsupportedOperationException();
    }

    static String of(JsonParser p) {
        StringWriter writer = new StringWriter();
        try (JsonGenerator generator = FACTORY.createGenerator(ObjectWriteContext.empty(), writer)) {
            // copies one value; the parser fails if the input ends inside of it
            int depth = 0;
            JsonToken token = p.currentToken();
            do {
                if (token == JsonToken.VALUE_NUMBER_INT || token == JsonToken.VALUE_NUMBER_FLOAT) {
                    // the parser validated the number, so its text is safe to write as is
                    generator.writeNumber(p.getString());
                } else {
                    generator.copyCurrentEvent(p);
                }
                if (token.isStructStart()) {
                    depth++;
                } else if (token.isStructEnd()) {
                    depth--;
                }
                if (depth > 0) {
                    token = p.nextToken();
                }
            } while (depth > 0);
        }
        return writer.toString();
    }
}
