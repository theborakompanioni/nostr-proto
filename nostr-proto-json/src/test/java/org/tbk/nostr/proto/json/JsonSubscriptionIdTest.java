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
    void itShouldReadValidSubscriptionIds() {
        for (String id : List.of("a", MAX_LENGTH_ID, "😀")) {
            String quoted = "\"%s\"".formatted(id);
            for (String template : REQUEST_TEMPLATES) {
                Request request = JsonReader.fromJson(template.formatted(quoted), Request.newBuilder());
                assertThat(JsonWriter.toJson(request), is(JsonWriter.toJson(REQUESTS.get(REQUEST_TEMPLATES.indexOf(template)).apply(id))));
            }
            for (String template : RESPONSE_TEMPLATES) {
                // must not throw
                JsonReader.fromJson(template.formatted(quoted), Response.newBuilder());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx\"", "1", "true", "null", "[]", "{}"})
    void itShouldFailToReadInvalidSubscriptionId(String id) {
        for (String template : REQUEST_TEMPLATES) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> JsonReader.fromJson(template.formatted(id), Request.newBuilder()), template);
            assertThat(e.getMessage(), is("Expected subscription id to be a non-empty string of at most 64 characters"));
        }
        for (String template : RESPONSE_TEMPLATES) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> JsonReader.fromJson(template.formatted(id), Response.newBuilder()), template);
            assertThat(e.getMessage(), is("Expected subscription id to be a non-empty string of at most 64 characters"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"})
    void itShouldFailToWriteInvalidSubscriptionId(String id) {
        for (Function<String, Request> request : REQUESTS) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> JsonWriter.toJson(request.apply(id)));
            assertThat(e.getMessage(), is("Expected subscription id to be a non-empty string of at most 64 characters"));
        }
        for (Function<String, Response> response : RESPONSES) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> JsonWriter.toJson(response.apply(id)));
            assertThat(e.getMessage(), is("Expected subscription id to be a non-empty string of at most 64 characters"));
        }
    }

    @Test
    void itShouldWriteMaxLengthSubscriptionId() {
        for (Function<String, Request> request : REQUESTS) {
            assertThat(JsonWriter.toJson(request.apply(MAX_LENGTH_ID)).contains(MAX_LENGTH_ID), is(true));
        }
        for (Function<String, Response> response : RESPONSES) {
            assertThat(JsonWriter.toJson(response.apply(MAX_LENGTH_ID)).contains(MAX_LENGTH_ID), is(true));
        }
    }
}
