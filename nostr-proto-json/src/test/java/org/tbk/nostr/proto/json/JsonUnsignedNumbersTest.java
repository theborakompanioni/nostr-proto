package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbk.nostr.proto.*;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unsigned protobuf fields ({@code uint64}/{@code uint32}) are read and written as unsigned JSON numbers: e.g.
 * {@code created_at} and {@code kind} of events (the event JSON and the serialization for signing must describe
 * the same number), {@code kinds}, {@code since}, {@code until} and {@code limit} of filters and {@code count}.
 */
class JsonUnsignedNumbersTest {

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

    @ParameterizedTest
    @ValueSource(strings = {"0", "9223372036854775807", "9223372036854775808", "18446744073709551615"})
    void itShouldRoundTripCreatedAt(String createdAt) {
        // 2^63 - 1 is the largest value written as a long, 2^63 the smallest written as a big integer
        String json = EVENT_JSON_TEMPLATE.formatted(createdAt, "1");

        Event event = JsonReader.fromJson(json, Event.newBuilder());
        assertThat(Long.toUnsignedString(event.getCreatedAt()), is(createdAt));
        assertThat(JsonWriter.toJson(event), is(json));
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
    @ValueSource(strings = {"-1", "18446744073709551616", "1.5", "1e-3", "\"1\"", "true", "[]"})
    void itShouldFailToReadInvalidCreatedAt(String createdAt) {
        String json = EVENT_JSON_TEMPLATE.formatted(createdAt, "1");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson(json, Event.newBuilder()));
        assertThat(e.getMessage(), is("Expected property 'created_at' to be an unsigned 64-bit integer"));

        IllegalArgumentException partial = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJsonPartial(json, Event.newBuilder()));
        assertThat(partial.getMessage(), is(e.getMessage()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "4294967296", "1.5", "false"})
    void itShouldFailToReadInvalidKind(String kind) {
        String json = EVENT_JSON_TEMPLATE.formatted("1", kind);

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson(json, Event.newBuilder()));
        assertThat(e.getMessage(), is("Expected property 'kind' to be an unsigned 32-bit integer"));

        IllegalArgumentException partial = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJsonPartial(json, Event.newBuilder()));
        assertThat(partial.getMessage(), is(e.getMessage()));
    }

    @Test
    void itShouldRoundTripMaxUnsignedNumbersOfFilter() {
        String json = """
                ["REQ","sub","""
                + "{\"kinds\":[4294967295],\"since\":18446744073709551615,\"until\":9223372036854775808,\"limit\":4294967295}]";

        Request request = JsonReader.fromJson(json, Request.newBuilder());
        assertThat(request.getReq().getFilters(0), is(Filter.newBuilder()
                .setKinds(KindList.newBuilder().addAllValues(List.of(-1)))
                .setSince(-1L)
                .setUntil(Long.MIN_VALUE)
                .setLimit(-1)
                .build()));
        assertThat(JsonWriter.toJson(request), is(json));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"kinds\":[-1]}",
            "{\"kinds\":[4294967296]}",
            "{\"since\":-1}",
            "{\"until\":18446744073709551616}",
            "{\"limit\":-1}",
    })
    void itShouldFailToReadFilterWithNumbersOutOfRange(String filter) {
        String json = "[\"REQ\",\"sub\",%s]".formatted(filter);
        String name = filter.substring(2, filter.indexOf('"', 2));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson(json, Request.newBuilder()));
        assertThat(e.getMessage(), containsString("'%s'".formatted(name)));
    }

    @Test
    void itShouldRoundTripMaxUnsignedCount() {
        String json = "[\"COUNT\",\"sub\",{\"count\":18446744073709551615,\"approximate\":false}]";

        Response response = JsonReader.fromJson(json, Response.newBuilder());
        assertThat(response.getCount().getResult().getCount(), is(-1L));
        assertThat(JsonWriter.toJson(response), is(json));
    }

    @Test
    void itShouldFailToReadNegativeCount() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJson(
                "[\"COUNT\",\"sub\",{\"count\":-1}]", Response.newBuilder()));
        assertThat(e.getMessage(), is("Expected property 'count' to be an unsigned 64-bit integer"));
    }
}
