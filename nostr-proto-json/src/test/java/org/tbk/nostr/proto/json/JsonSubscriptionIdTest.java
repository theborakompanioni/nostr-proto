package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbk.nostr.proto.*;

import java.util.List;
import java.util.function.Function;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * NIP-01: {@code <subscription_id>} is an arbitrary, non-empty string of max length 64 chars.
 *
 * <p>The reader requires a string, {@link Nip01Validator} checks the length.
 */
class JsonSubscriptionIdTest {

    private static final String EVENT_JSON = """
            {"id":"00","pubkey":"00","created_at":1,"kind":1,"tags":[],"content":"","sig":"00"}""";

    private static final String MAX_LENGTH_ID = "x".repeat(64);

    private static final List<String> REQUEST_TEMPLATES = List.of(
            "[\"REQ\", %s, {}]",
            "[\"CLOSE\", %s]",
            "[\"COUNT\", %s, {}]"
    );

    private static final List<String> RESPONSE_TEMPLATES = List.of(
            "[\"EVENT\", %s, " + EVENT_JSON + "]",
            "[\"EOSE\", %s]",
            "[\"CLOSED\", %s, \"\"]",
            "[\"COUNT\", %s, {\"count\": 1}]"
    );

    private static final List<Function<String, Request>> REQUESTS = List.of(
            id -> Request.newBuilder().setReq(ReqRequest.newBuilder().setId(id).addFilters(Filter.newBuilder())).build(),
            id -> Request.newBuilder().setClose(CloseRequest.newBuilder().setId(id)).build(),
            id -> Request.newBuilder().setCount(CountRequest.newBuilder().setId(id).addFilters(Filter.newBuilder())).build()
    );

    private static final List<Function<String, Response>> RESPONSES = List.of(
            id -> Response.newBuilder().setEvent(EventResponse.newBuilder().setSubscriptionId(id)
                    .setEvent(Event.newBuilder().setId(ByteString.fromHex("00")))).build(),
            id -> Response.newBuilder().setEose(EoseResponse.newBuilder().setSubscriptionId(id)).build(),
            id -> Response.newBuilder().setClosed(ClosedResponse.newBuilder().setSubscriptionId(id)).build(),
            id -> Response.newBuilder().setCount(CountResponse.newBuilder().setSubscriptionId(id)
                    .setResult(CountResult.newBuilder().setCount(1))).build()
    );

    @Test
    void itShouldReadAndWriteAnySubscriptionId() {
        // the reader and writer check the structure only; the length is checked by Nip01Validator
        for (String id : List.of("a", MAX_LENGTH_ID, "😀", "", MAX_LENGTH_ID + "x")) {
            String quoted = "\"%s\"".formatted(id);
            for (String template : REQUEST_TEMPLATES) {
                Request request = JsonReader.fromJson(template.formatted(quoted), Request.newBuilder());
                assertThat(JsonWriter.toJson(request), is(JsonWriter.toJson(REQUESTS.get(REQUEST_TEMPLATES.indexOf(template)).apply(id))));
            }
            for (String template : RESPONSE_TEMPLATES) {
                // must not throw
                JsonReader.fromJson(template.formatted(quoted), Response.newBuilder());
            }
            for (Function<String, Request> request : REQUESTS) {
                assertThat(JsonWriter.toJson(request.apply(id)).contains(quoted), is(true));
            }
            for (Function<String, Response> response : RESPONSES) {
                assertThat(JsonWriter.toJson(response.apply(id)).contains(quoted), is(true));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "true", "null", "[]", "{}"})
    void itShouldFailToReadNonStringSubscriptionId(String id) {
        for (String template : REQUEST_TEMPLATES) {
            InvalidMessageException e = assertThrows(InvalidMessageException.class,
                    () -> JsonReader.fromJson(template.formatted(id), Request.newBuilder()), template);
            assertThat(e.getMessage(), is("Expected subscription id to be a string"));
            assertThat(e.getSubscriptionId().isPresent(), is(false));
        }
        for (String template : RESPONSE_TEMPLATES) {
            InvalidMessageException e = assertThrows(InvalidMessageException.class,
                    () -> JsonReader.fromJson(template.formatted(id), Response.newBuilder()), template);
            assertThat(e.getMessage(), is("Expected subscription id to be a string"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"})
    void itShouldReportInvalidSubscriptionIdWhenValidating(String id) {
        for (Function<String, Request> request : REQUESTS) {
            List<Nip01Validator.Violation> violations = Nip01Validator.validate(request.apply(id));
            assertThat(violations.size(), is(1));
            assertThat(violations.getFirst().message(), is("Expected subscription id to be 1 to 64 characters"));
            assertThat(violations.getFirst().subscriptionId(), is(id));
        }
    }

    @Test
    void itShouldAcceptMaxLengthSubscriptionIdWhenValidating() {
        for (Function<String, Request> request : REQUESTS) {
            assertThat(Nip01Validator.validate(request.apply(MAX_LENGTH_ID)).isEmpty(), is(true));
        }
    }
}
