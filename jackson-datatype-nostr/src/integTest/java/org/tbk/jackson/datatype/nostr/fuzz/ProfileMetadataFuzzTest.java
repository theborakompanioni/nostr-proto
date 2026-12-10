package org.tbk.jackson.datatype.nostr.fuzz;

import com.code_intelligence.jazzer.junit.FuzzTest;
import org.tbk.nostr.proto.ProfileMetadata;
import org.tbk.nostr.proto.json.JsonReader;
import org.tbk.nostr.proto.json.JsonWriter;

import java.nio.charset.StandardCharsets;

/**
 * Fuzzes the readers of profile metadata (see {@link FuzzChecks}); there are no NIP-01 rules to validate.
 * Replayed by {@code integrationTest}, fuzzed with {@code just fuzz ProfileMetadataFuzzTest}.
 */
class ProfileMetadataFuzzTest {

    @FuzzTest(maxDuration = "10m")
    void readProfileMetadata(byte[] data) {
        // raw bytes, so that committed inputs are exactly what is read; UTF-8, like WebSocket text frames
        FuzzChecks.check(new String(data, StandardCharsets.UTF_8),
                it -> JsonReader.fromJson(it, ProfileMetadata.newBuilder()),
                ProfileMetadata.class,
                JsonWriter::toJson,
                null,
                ProfileMetadata::equals);
    }
}
