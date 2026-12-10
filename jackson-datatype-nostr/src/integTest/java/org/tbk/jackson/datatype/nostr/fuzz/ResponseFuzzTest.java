package org.tbk.jackson.datatype.nostr.fuzz;

import com.code_intelligence.jazzer.junit.FuzzTest;
import org.tbk.nostr.proto.Response;
import org.tbk.nostr.proto.json.JsonReader;
import org.tbk.nostr.proto.json.JsonWriter;
import org.tbk.nostr.proto.json.Nip01Validator;

import java.nio.charset.StandardCharsets;

/**
 * Fuzzes the readers of relay messages (see {@link FuzzChecks}). Replayed by {@code integrationTest},
 * fuzzed with {@code just fuzz ResponseFuzzTest}.
 */
class ResponseFuzzTest {

    @FuzzTest(maxDuration = "10m")
    void readResponse(byte[] data) {
        // raw bytes, so that committed inputs are exactly what is read; UTF-8, like WebSocket text frames
        FuzzChecks.check(new String(data, StandardCharsets.UTF_8),
                it -> JsonReader.fromJson(it, Response.newBuilder()),
                Response.class,
                JsonWriter::toJson,
                Nip01Validator.responses(),
                FuzzChecks::sameResponse);
    }
}
