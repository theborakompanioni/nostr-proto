package org.tbk.jackson.datatype.nostr.fuzz;

import com.code_intelligence.jazzer.junit.FuzzTest;
import org.tbk.nostr.proto.Response;
import org.tbk.nostr.proto.json.JsonReader;
import org.tbk.nostr.proto.json.JsonWriter;
import org.tbk.nostr.proto.json.Nip01Validator;

import java.nio.charset.StandardCharsets;

/**
 * Fuzzes the readers of relay messages, see {@link FuzzChecks}.
 */
class ResponseFuzzTest {

    @FuzzTest
    void readResponse(byte[] data) {
        FuzzChecks.check(new String(data, StandardCharsets.UTF_8),
                it -> JsonReader.fromJson(it, Response.newBuilder()),
                Response.class,
                JsonWriter::toJson,
                Nip01Validator.responses(),
                FuzzChecks::sameResponse);
    }
}
