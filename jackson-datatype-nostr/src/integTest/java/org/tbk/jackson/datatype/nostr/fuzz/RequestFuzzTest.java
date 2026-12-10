package org.tbk.jackson.datatype.nostr.fuzz;

import com.code_intelligence.jazzer.junit.FuzzTest;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.json.JsonReader;
import org.tbk.nostr.proto.json.JsonWriter;
import org.tbk.nostr.proto.json.Nip01Validator;

import java.nio.charset.StandardCharsets;

/**
 * Fuzzes the readers of client messages, see {@link FuzzChecks}.
 */
class RequestFuzzTest {

    @FuzzTest
    void readRequest(byte[] data) {
        FuzzChecks.check(new String(data, StandardCharsets.UTF_8),
                it -> JsonReader.fromJson(it, Request.newBuilder()),
                Request.class,
                JsonWriter::toJson,
                Nip01Validator.requests(),
                FuzzChecks::sameRequest);
    }
}
