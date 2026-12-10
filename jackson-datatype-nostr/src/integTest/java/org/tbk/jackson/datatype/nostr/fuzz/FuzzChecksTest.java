package org.tbk.jackson.datatype.nostr.fuzz;

import org.junit.jupiter.api.Test;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.UnknownMessage;
import org.tbk.nostr.proto.json.InvalidMessageException;
import org.tbk.nostr.proto.json.JsonReader;
import org.tbk.nostr.proto.json.JsonWriter;
import org.tbk.nostr.proto.json.Nip01Validator;

import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FuzzChecksTest {
    private static final String ID = "a".repeat(64);

    private static final String VALID_REQUEST = """
            ["REQ","sub1",{"ids":["%s"],"authors":["%s"],"kinds":[1,7],"#e":["%s"],"#alt":["x"],\
            "since":1,"until":2,"limit":10,"search":"q"},{}]""".formatted(ID, ID, ID);

    private static final Function<String, Request> READ = it -> JsonReader.fromJson(it, Request.newBuilder());

    private static void checkRequest(String input, Function<String, Request> read, Function<Request, String> write) {
        FuzzChecks.check(input, read, Request.class, write, Nip01Validator.requests(), FuzzChecks::sameRequest);
    }

    @Test
    void itShouldRejectBothForMalformedJson() {
        assertThatCode(() -> checkRequest("[", READ, JsonWriter::toJson)).doesNotThrowAnyException();
    }

    @Test
    void itShouldRejectBothForInvalidValue() {
        // the Jackson module throws the InvalidMessageException of JsonReader as is (no JacksonException)
        assertThatCode(() -> checkRequest("[\"REQ\",\"sub\",{\"search\":5}]", READ, JsonWriter::toJson))
                .doesNotThrowAnyException();
    }

    @Test
    void itShouldAcceptValidRequest() {
        assertThatCode(() -> checkRequest(VALID_REQUEST, READ, JsonWriter::toJson)).doesNotThrowAnyException();
    }

    @Test
    void itShouldAcceptJsonNullAsKnownDifference() {
        assertThatCode(() -> checkRequest("null", READ, JsonWriter::toJson)).doesNotThrowAnyException();
    }

    @Test
    void itShouldCompareUnknownMessagesByJsonValue() {
        assertThatCode(() -> checkRequest("[\"NEG-OPEN\", \"s\" , {}]", READ, JsonWriter::toJson))
                .doesNotThrowAnyException();
    }

    @Test
    void itShouldReportDisagreement() {
        Function<String, Request> alwaysRejects = it -> {
            throw new InvalidMessageException("rejected");
        };
        assertThatThrownBy(() -> checkRequest(VALID_REQUEST, alwaysRejects, JsonWriter::toJson))
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void itShouldReportDisagreementWhenOnlyJacksonRejects() {
        Request valid = READ.apply(VALID_REQUEST);
        assertThatThrownBy(() -> checkRequest("[", it -> valid, JsonWriter::toJson))
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void itShouldReportDifferentResults() {
        assertThatThrownBy(() -> FuzzChecks.check(VALID_REQUEST, READ, Request.class, JsonWriter::toJson,
                Nip01Validator.requests(), (a, b) -> false))
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void itShouldTellUnknownMessagesWithDifferentJsonApart() {
        Request a = Request.newBuilder().setUnknown(UnknownMessage.newBuilder()
                .setType("NEG-OPEN").setJson("[\"NEG-OPEN\",\"s\",{}]")).build();
        Request b = Request.newBuilder().setUnknown(UnknownMessage.newBuilder()
                .setType("NEG-OPEN").setJson("[\"NEG-OPEN\",\"s\",{\"a\":1}]")).build();
        assertThat(FuzzChecks.sameRequest(a, b)).isFalse();
    }

    @Test
    void itShouldPropagateUnexpectedExceptions() {
        Function<String, Request> broken = it -> {
            throw new IllegalStateException("broken");
        };
        assertThatThrownBy(() -> checkRequest(VALID_REQUEST, broken, JsonWriter::toJson))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void itShouldReportBrokenRoundTrip() {
        assertThatThrownBy(() -> checkRequest(VALID_REQUEST, READ, it -> "[\"CLOSE\",\"x\"]"))
                .isInstanceOf(AssertionError.class);
    }
}
