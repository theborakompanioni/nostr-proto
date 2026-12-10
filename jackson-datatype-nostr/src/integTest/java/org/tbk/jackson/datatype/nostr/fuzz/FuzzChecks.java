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
 * The checks every fuzz test runs on one untrusted input. Any throwable that escapes {@link #check} is
 * a finding: either an unexpected exception of a reader, or an {@link AssertionError} of a check.
 * Messages never include the input (Jazzer saves the input of a finding anyway).
 */
final class FuzzChecks {

    static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new NostrModule())
            .build();

    private FuzzChecks() {
        throw new UnsupportedOperationException();
    }

    /**
     * Reads the input with {@code read} (contract: a result or {@link InvalidMessageException}) and with
     * {@link #MAPPER} (agreement: both accept with the {@code same} result, or both reject); an accepted
     * message must survive writing and reading again (round trip), and the {@code validator}, if given,
     * must not throw.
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
            if (jackson == null) {
                // documented difference: Jackson reads the JSON `null` as `null`, JsonReader rejects it
                assertTrue(MAPPER.readTree(input).isNull(), "Jackson read a value other than JSON null as null");
                assertTrue(direct == null, "JsonReader accepted JSON null");
                return;
            }
        } catch (JacksonException | InvalidMessageException e) {
            // Jackson's own parser throws JacksonException (e.g. malformed JSON); errors of JsonReader,
            // which the deserializers delegate to, are thrown as is
            jacksonRejected = true;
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
     * Compares requests with {@code equals}, except unknown messages, which are compared by type and JSON
     * value: Jackson does not keep whitespace and escapes of their text (see README).
     */
    static boolean sameRequest(Request a, Request b) {
        if (a.getKindCase() == Request.KindCase.UNKNOWN && b.getKindCase() == Request.KindCase.UNKNOWN) {
            return sameUnknown(a.getUnknown(), b.getUnknown());
        }
        return a.equals(b);
    }

    /**
     * Compares responses like {@link #sameRequest(Request, Request)}.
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
