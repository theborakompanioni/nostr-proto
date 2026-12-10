package org.tbk.jackson.datatype.nostr.fuzz;

import com.code_intelligence.jazzer.junit.FuzzTest;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.json.InvalidMessageException;
import org.tbk.nostr.proto.json.JsonReader;

import java.nio.charset.StandardCharsets;

/**
 * Fuzzes {@link JsonReader#fromJsonPartial(String, Event.Builder)}: only checks that it returns or throws
 * {@link InvalidMessageException}, as there is no Jackson counterpart.
 */
class EventPartialFuzzTest {

    @FuzzTest
    void readEventPartial(byte[] data) {
        try {
            JsonReader.fromJsonPartial(new String(data, StandardCharsets.UTF_8), Event.newBuilder());
        } catch (InvalidMessageException e) {
            // rejected, as expected for most inputs
        }
    }
}
