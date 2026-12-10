package org.tbk.jackson.datatype.nostr.fuzz;

import com.code_intelligence.jazzer.junit.FuzzTest;
import org.tbk.nostr.proto.ProfileMetadata;
import org.tbk.nostr.proto.json.JsonReader;
import org.tbk.nostr.proto.json.JsonWriter;

import java.nio.charset.StandardCharsets;

/**
 * Fuzzes the readers of profile metadata, see {@link FuzzChecks}.
 */
class ProfileMetadataFuzzTest {

    @FuzzTest
    void readProfileMetadata(byte[] data) {
        FuzzChecks.check(new String(data, StandardCharsets.UTF_8),
                it -> JsonReader.fromJson(it, ProfileMetadata.newBuilder()),
                ProfileMetadata.class,
                JsonWriter::toJson,
                null,
                ProfileMetadata::equals);
    }
}
