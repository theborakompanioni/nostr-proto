package org.tbk.jackson.datatype.nostr.fuzz;

import com.code_intelligence.jazzer.junit.FuzzTest;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.json.JsonReader;
import org.tbk.nostr.proto.json.JsonWriter;
import org.tbk.nostr.proto.json.Nip01Validator;

import java.nio.charset.StandardCharsets;

/**
 * Fuzzes the readers of events (see {@link FuzzChecks}). Replayed by {@code integrationTest},
 * fuzzed with {@code just fuzz EventFuzzTest}.
 */
class EventFuzzTest {

    @FuzzTest(maxDuration = "10m")
    void readEvent(byte[] data) {
        // raw bytes, so that committed inputs are exactly what is read; UTF-8, like WebSocket text frames
        FuzzChecks.check(new String(data, StandardCharsets.UTF_8),
                it -> JsonReader.fromJson(it, Event.newBuilder()),
                Event.class,
                JsonWriter::toJson,
                Nip01Validator.events(),
                Event::equals);
    }
}
