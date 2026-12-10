package org.tbk.jackson.datatype.nostr.fuzz;

import com.google.protobuf.Message;
import org.tbk.jackson.datatype.nostr.NostrModule;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.Response;
import org.tbk.nostr.proto.UnknownMessage;
import org.tbk.nostr.proto.json.InvalidMessageException;
import org.tbk.nostr.proto.json.NostrValidator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * The checks every fuzz test runs on one input; anything that escapes {@link #check} is a finding.
 * Fuzz tests take raw bytes (so committed inputs are exactly what is read) and decode them as UTF-8,
 * like WebSocket text frames.
 */
final class FuzzChecks {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new NostrModule())
            .build();

    private FuzzChecks() {
        throw new UnsupportedOperationException();
    }

    /**
     * Checks that {@code read} returns a message or throws {@link InvalidMessageException}, that Jackson
     * agrees, that the message survives a round trip, and that the {@code validator} (if any) does not throw.
     */
    static <T extends Message> void check(String input,
                                          Function<String, T> read,
                                          Class<T> type,
                                          Function<T, String> write,
                                          NostrValidator<T> validator,
                                          BiPredicate<T, T> same) {
        T direct;
        try {
            direct = read.apply(input);
        } catch (InvalidMessageException e) {
            direct = null;
        }

        boolean jacksonRejected = false;
        T jackson = null;
        try {
            jackson = MAPPER.readValue(input, type);
        } catch (JacksonException | InvalidMessageException e) {
            // JacksonException from Jackson's parser, InvalidMessageException (as is) from JsonReader
            jacksonRejected = true;
        }
        if (!jacksonRejected && jackson == null) {
            // documented difference: Jackson reads the JSON `null` as `null`, JsonReader rejects it
            assertTrue(MAPPER.readTree(input).isNull(), "Jackson read a value other than JSON null as null");
            assertTrue(direct == null, "JsonReader accepted JSON null");
            return;
        }

        assertTrue((direct == null) == jacksonRejected, direct == null
                ? "JsonReader rejected, Jackson accepted"
                : "JsonReader accepted, Jackson rejected");
        if (direct == null) {
            return;
        }
        assertTrue(same.test(direct, jackson), "JsonReader and Jackson read different messages");

        T reread;
        try {
            reread = read.apply(write.apply(direct));
        } catch (InvalidMessageException e) {
            throw new AssertionError("written message could not be read again", e);
        }
        assertTrue(direct.equals(reread), "message changed after writing and reading it again");

        if (validator != null) {
            validator.validate(direct);
        }
    }

    /**
     * Like {@code equals}, but compares unknown messages by JSON value (Jackson does not keep their text).
     */
    static boolean sameRequest(Request a, Request b) {
        if (a.getKindCase() == Request.KindCase.UNKNOWN && b.getKindCase() == Request.KindCase.UNKNOWN) {
            return sameUnknown(a.getUnknown(), b.getUnknown());
        }
        return a.equals(b);
    }

    /**
     * Like {@link #sameRequest(Request, Request)}.
     */
    static boolean sameResponse(Response a, Response b) {
        if (a.getKindCase() == Response.KindCase.UNKNOWN && b.getKindCase() == Response.KindCase.UNKNOWN) {
            return sameUnknown(a.getUnknown(), b.getUnknown());
        }
        return a.equals(b);
    }

    private static boolean sameUnknown(UnknownMessage a, UnknownMessage b) {
        return a.getType().equals(b.getType())
                && MAPPER.readTree(a.getJson()).equals(MAPPER.readTree(b.getJson()));
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
