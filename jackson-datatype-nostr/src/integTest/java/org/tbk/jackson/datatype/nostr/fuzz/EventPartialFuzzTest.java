package org.tbk.jackson.datatype.nostr.fuzz;

import com.code_intelligence.jazzer.junit.FuzzTest;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.json.InvalidMessageException;
import org.tbk.nostr.proto.json.JsonReader;

import java.nio.charset.StandardCharsets;

/**
 * Fuzzes {@link JsonReader#fromJsonPartial(String, Event.Builder)}: only the contract is checked (a result
 * or {@link InvalidMessageException}), as there is no Jackson counterpart and a partial event is not
 * written. Replayed by {@code integrationTest}, fuzzed with {@code just fuzz EventPartialFuzzTest}.
 */
class EventPartialFuzzTest {

    @FuzzTest(maxDuration = "10m")
    void readEventPartial(byte[] data) {
        try {
            JsonReader.fromJsonPartial(new String(data, StandardCharsets.UTF_8), Event.newBuilder());
        } catch (InvalidMessageException e) {
            // rejected, as expected for most inputs
        }
    }
}
