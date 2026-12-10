package org.tbk.jackson.datatype.nostr;

import org.junit.jupiter.api.Test;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.Request;
import tools.jackson.core.exc.StreamConstraintsException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Deeply nested and very large input, beyond the reach of the fuzz tests (which generate inputs of at
 * most 4 KB), read with a default {@link ObjectMapper}. Pins today's behavior: neither a hang nor an
 * {@link Error}.
 *
 * <p>Strings are shorter than in {@code JsonReaderSizeTest} of nostr-proto-json: the module copies the
 * input before it is read by {@code JsonReader}, so it needs more memory (a 50 MB string does not fit
 * into the 512 MB heap of the tests).
 */
class NostrModuleSizeTest {
    private static final ObjectMapper objectMapper = JsonMapper.builder()
            .addModule(new NostrModule())
            .build();

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static final int DEPTH = 100_000;
    private static final int LENGTH = 20 * 1024 * 1024;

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

    private static Object outcome(Callable<Object> read) {
        return assertTimeoutPreemptively(TIMEOUT, () -> {
            try {
                return read.call();
            } catch (StreamConstraintsException e) {
                return e;
            }
        });
    }

    private static Object readRequest(String json) {
        return outcome(() -> objectMapper.readValue(json, Request.class));
    }

    private static void assertRejectedByParser(Object outcome) {
        // Jackson's parser limits the nesting depth (default of 500), before the module reads anything
        assertThat(outcome).isInstanceOf(StreamConstraintsException.class);
    }

    @Test
    void itShouldRejectDeeplyNestedArrays() {
        assertRejectedByParser(readRequest(nested(DEPTH)));
    }

    @Test
    void itShouldRejectDeeplyNestedFilterValues() {
        assertRejectedByParser(readRequest("[\"REQ\",\"s\",{\"#e\":" + nested(DEPTH) + "}]"));
    }

    @Test
    void itShouldRejectDeeplyNestedTags() {
        assertRejectedByParser(readRequest("[\"EVENT\"," + event("[" + nested(DEPTH) + "]", "") + "]"));
    }

    @Test
    void itShouldReadLongContent() {
        assertThat(readRequest("[\"EVENT\"," + event("[]", "a".repeat(LENGTH)) + "]"))
                .isInstanceOfSatisfying(Request.class,
                        it -> assertThat(it.getEvent().getEvent().getContent()).hasSize(LENGTH));
    }

    @Test
    void itShouldReadLongSubscriptionIds() {
        assertThat(readRequest("[\"CLOSE\",\"" + "a".repeat(LENGTH) + "\"]"))
                .isInstanceOfSatisfying(Request.class, it -> assertThat(it.getClose().getId()).hasSize(LENGTH));
    }

    @Test
    void itShouldReadEventsWithLongContent() {
        String json = event("[]", "a".repeat(LENGTH));
        assertThat(outcome(() -> objectMapper.readValue(json, Event.class)))
                .isInstanceOfSatisfying(Event.class, it -> assertThat(it.getContent()).hasSize(LENGTH));
    }
}
