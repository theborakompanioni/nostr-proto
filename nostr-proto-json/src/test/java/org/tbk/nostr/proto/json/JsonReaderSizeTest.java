package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.Request;

import java.time.Duration;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Deeply nested and very large input, beyond the reach of the fuzz tests (which generate inputs of at
 * most 4 KB). Pins today's behavior: neither a hang nor an {@link Error}.
 */
class JsonReaderSizeTest {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static final int DEPTH = 100_000;
    private static final int LENGTH = 50 * 1024 * 1024;

    private static final String ID = "a".repeat(64);
    private static final String SIG = "b".repeat(128);

    private static String nested(int depth) {
        return "[".repeat(depth) + "]".repeat(depth);
    }

    private static String event(String tags, String content) {
        return """
                {"id":"%s","pubkey":"%s","created_at":1,"kind":1,"tags":%s,"content":"%s","sig":"%s"}"""
                .formatted(ID, ID, tags, content, SIG);
    }

    private static String deepArray() {
        return nested(DEPTH);
    }

    private static String deepFilterValue() {
        return "[\"REQ\",\"s\",{\"#e\":" + nested(DEPTH) + "}]";
    }

    private static String deepTag() {
        return "[\"EVENT\"," + event("[" + nested(DEPTH) + "]", "") + "]";
    }

    private static String longContent() {
        return "[\"EVENT\"," + event("[]", "a".repeat(LENGTH)) + "]";
    }

    private static String longSubscriptionId() {
        return "[\"CLOSE\",\"" + "a".repeat(LENGTH) + "\"]";
    }

    private static Object outcome(Supplier<Object> read) {
        return assertTimeoutPreemptively(TIMEOUT, () -> {
            try {
                return read.get();
            } catch (InvalidMessageException e) {
                return e;
            }
        });
    }

    private static Object readRequest(String json) {
        return outcome(() -> JsonReader.fromJson(json, Request.newBuilder()));
    }

    private static void assertRejectedAsInvalidJson(Object outcome) {
        // the parser limits the nesting depth (jackson-jr's default of 500)
        assertThat(outcome).isInstanceOfSatisfying(InvalidMessageException.class,
                it -> assertThat(it).hasMessage("Invalid JSON"));
    }

    @Test
    void itShouldRejectDeeplyNestedArrays() {
        assertRejectedAsInvalidJson(readRequest(deepArray()));
    }

    @Test
    void itShouldRejectDeeplyNestedFilterValues() {
        assertRejectedAsInvalidJson(readRequest(deepFilterValue()));
    }

    @Test
    void itShouldRejectDeeplyNestedTags() {
        assertRejectedAsInvalidJson(readRequest(deepTag()));
    }

    @Test
    void itShouldReadLongContent() {
        // no limit on the length of strings is reached (today, only memory limits the length)
        assertThat(readRequest(longContent())).isInstanceOfSatisfying(Request.class,
                it -> assertThat(it.getEvent().getEvent().getContent()).hasSize(LENGTH));
    }

    @Test
    void itShouldReadLongSubscriptionIds() {
        // too long for NIP-01, which Nip01Validator reports
        assertThat(readRequest(longSubscriptionId())).isInstanceOfSatisfying(Request.class,
                it -> assertThat(it.getClose().getId()).hasSize(LENGTH));
    }

    @Test
    void itShouldReadEventsWithLongContent() {
        String json = event("[]", "a".repeat(LENGTH));
        assertThat(outcome(() -> JsonReader.fromJson(json, Event.newBuilder())))
                .isInstanceOfSatisfying(Event.class, it -> assertThat(it.getContent()).hasSize(LENGTH));
    }
}
