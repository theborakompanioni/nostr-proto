package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbk.nostr.proto.Event;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@code created_at} ({@code uint64}) and {@code kind} ({@code uint32}) are unsigned: the event JSON and the
 * serialization for signing must describe the same number.
 */
class JsonEventNumbersTest {

    private static final String EVENT_JSON_TEMPLATE = """
            {"id":"00","pubkey":"00","created_at":%s,"kind":%s,"tags":[],"content":"","sig":"00"}""";

    @Test
    void itShouldWriteSameUnsignedNumbersInEventAndSigningJson() {
        Event event = Event.newBuilder()
                .setCreatedAt(-1L) // 2^64 - 1
                .setKind(-1) // 2^32 - 1
                .build();

        assertThat(JsonWriter.toJson(event), containsString("\"created_at\":18446744073709551615,\"kind\":4294967295,"));
        assertThat(JsonWriter.toJsonForSigning(event), containsString(",18446744073709551615,4294967295,"));
    }

    @Test
    void itShouldReadMaxUnsignedNumbers() {
        String json = EVENT_JSON_TEMPLATE.formatted("18446744073709551615", "4294967295");

        Event event = JsonReader.fromJson(json, Event.newBuilder());
        assertThat(event.getCreatedAt(), is(-1L));
        assertThat(event.getKind(), is(-1));
        assertThat(JsonWriter.toJson(event), is(json));

        Event partial = JsonReader.fromJsonPartial(json, Event.newBuilder()).build();
        assertThat(partial, is(event));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "18446744073709551616"})
    void itShouldFailToReadCreatedAtOutOfRange(String createdAt) {
        String json = EVENT_JSON_TEMPLATE.formatted(createdAt, "1");

        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJson(json, Event.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJsonPartial(json, Event.newBuilder()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "4294967296"})
    void itShouldFailToReadKindOutOfRange(String kind) {
        String json = EVENT_JSON_TEMPLATE.formatted("1", kind);

        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJson(json, Event.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJsonPartial(json, Event.newBuilder()));
    }

    @Test
    void itShouldFailToReadEmptyTagOfCompleteEvent() {
        // NIP-01: a tag is an array of one or more strings; dropping it would change the event id
        String json = """
                {"id":"00","pubkey":"00","created_at":1,"kind":1,"tags":[[]],"content":"","sig":"00"}""";

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson(json, Event.newBuilder()));
        assertThat(e.getMessage(), is("Expected 'tags[0]' to contain at least one string"));
    }
}
