package org.tbk.jackson.datatype.nostr.fuzz;

import org.junit.jupiter.api.Test;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.ProfileMetadata;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.Response;
import org.tbk.nostr.proto.json.JsonReader;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Committed inputs named {@code valid-*} must be read successfully, so that the fuzzer starts from
 * messages that reach deep into the readers (and not from inputs both readers reject early).
 */
class SeedsTest {

    @Test
    void itShouldReadValidRequestSeeds() throws IOException, URISyntaxException {
        assertValidSeeds("RequestFuzzTestInputs/readRequest", it -> JsonReader.fromJson(it, Request.newBuilder()));
    }

    @Test
    void itShouldReadValidResponseSeeds() throws IOException, URISyntaxException {
        assertValidSeeds("ResponseFuzzTestInputs/readResponse", it -> JsonReader.fromJson(it, Response.newBuilder()));
    }

    @Test
    void itShouldReadValidEventSeeds() throws IOException, URISyntaxException {
        assertValidSeeds("EventFuzzTestInputs/readEvent", it -> JsonReader.fromJson(it, Event.newBuilder()));
    }

    @Test
    void itShouldReadValidPartialEventSeeds() throws IOException, URISyntaxException {
        assertValidSeeds("EventPartialFuzzTestInputs/readEventPartial",
                it -> JsonReader.fromJsonPartial(it, Event.newBuilder()));
    }

    @Test
    void itShouldReadValidProfileMetadataSeeds() throws IOException, URISyntaxException {
        assertValidSeeds("ProfileMetadataFuzzTestInputs/readProfileMetadata",
                it -> JsonReader.fromJson(it, ProfileMetadata.newBuilder()));
    }

    private static void assertValidSeeds(String directory, Consumer<String> read) throws IOException, URISyntaxException {
        Path path = Path.of(Objects.requireNonNull(SeedsTest.class.getResource(directory), directory).toURI());
        List<Path> seeds;
        try (Stream<Path> files = Files.list(path)) {
            seeds = files.filter(it -> it.toFile().getName().startsWith("valid-")).toList();
        }
        assertThat(seeds).isNotEmpty();
        for (Path seed : seeds) {
            String input = Files.readString(seed, StandardCharsets.UTF_8);
            assertThatCode(() -> read.accept(input)).as(seed.toFile().getName()).doesNotThrowAnyException();
        }
    }
}
