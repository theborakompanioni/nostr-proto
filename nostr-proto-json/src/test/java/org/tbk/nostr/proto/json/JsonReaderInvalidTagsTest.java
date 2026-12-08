package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbk.nostr.proto.Event;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonReaderInvalidTagsTest {

    private static final String EVENT_TEMPLATE = """
            {
              "id" : "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
              "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
              "created_at" : 1,
              "kind" : 1,
              "tags" : %s,
              "content" : "GM",
              "sig" : ""
            }
            """;

    @ParameterizedTest
    @ValueSource(strings = {
            "\"x\"",
            "1",
            "true",
            "{ }",
            "[ \"x\" ]",
            "[ 1 ]",
            "[ null ]",
            "[ { } ]",
            "[ [ 1 ] ]",
            "[ [ null ] ]",
            "[ [ \"e\", 1 ] ]",
            "[ [ \"e\", null ] ]",
            "[ [ \"e\", [ \"nested\" ] ] ]",
            "[ [ \"e\", { } ] ]",
            "[ [ ] ]",
            "[ [ \"e\" ], [ ] ]",
    })
    void itShouldFailToReadEventWithInvalidTags(String tags) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson(EVENT_TEMPLATE.formatted(tags), Event.newBuilder()));

        assertThat(e.getMessage(), containsString("tags"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"x\"",
            "1",
            "true",
            "{ }",
            "[ \"x\" ]",
            "[ 1 ]",
            "[ null ]",
            "[ { } ]",
            "[ [ 1 ] ]",
            "[ [ null ] ]",
            "[ [ \"e\", 1 ] ]",
            "[ [ \"e\", null ] ]",
            "[ [ \"e\", [ \"nested\" ] ] ]",
            "[ [ \"e\", { } ] ]",
            "[ [ ] ]",
            "[ [ \"e\" ], [ ] ]",
    })
    void itShouldFailToReadPartialEventWithInvalidTags(String tags) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJsonPartial("{ \"tags\" : %s }".formatted(tags), Event.newBuilder()));

        assertThat(e.getMessage(), containsString("tags"));
    }

    @Test
    void itShouldFailToReadEmptyTagOfCompleteEvent() {
        // NIP-01: a tag is an array of one or more strings; dropping it would change the event id
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson(EVENT_TEMPLATE.formatted("[ [ ] ]"), Event.newBuilder()));

        assertThat(e.getMessage(), is("Expected 'tags[0]' to contain at least one string"));
    }
}
