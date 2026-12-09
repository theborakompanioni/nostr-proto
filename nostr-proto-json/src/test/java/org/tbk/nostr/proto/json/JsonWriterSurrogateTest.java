package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;
import org.tbk.nostr.identity.Signer;
import org.tbk.nostr.identity.SimpleSigner;
import org.tbk.nostr.proto.*;
import org.tbk.nostr.util.MoreEvents;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.sameInstance;

/**
 * Lone surrogates cannot be encoded in UTF-8; written raw, they would be replaced with {@code ?}
 * when sent, which changes the content and thus the id of events.
 */
class JsonWriterSurrogateTest {

    private static final Signer testSigner = SimpleSigner.fromPrivateKeyHex("958c7ed568943914f3763e1034883710d8d33eb2ad20b41b0db7babff50a238e");

    private static final String CONTENT = "a" + (char) 0xd800 + "b" + (char) 0xdc00 + "c😀" + (char) 0xdbff;

    private static Event event() {
        return MoreEvents.finalize(testSigner, Event.newBuilder()
                .setCreatedAt(1)
                .setKind(1)
                .addTags(TagValue.newBuilder().setName("t").addValues("x" + (char) 0xdc00))
                .setContent(CONTENT));
    }

    private static String sent(String json) {
        return new String(json.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    @Test
    void itShouldEscapeLoneSurrogatesOfEvents() {
        Event event = event();

        String json = JsonWriter.toJson(event);

        assertThat(json, containsString("\"content\":\"a\\ud800b\\udc00c😀\\udbff\""));
        assertThat(json, containsString("[\"t\",\"x\\udc00\"]"));
        assertThat(JsonReader.fromJson(sent(json), Event.newBuilder()), is(event));
    }

    @Test
    void itShouldKeepTheEventIdWhenSent() {
        Event event = event();

        Event received = JsonReader.fromJson(sent(JsonWriter.toJson(event)), Event.newBuilder());

        assertThat(MoreEvents.verifySignature(received), is(received));
    }

    @Test
    void itShouldEscapeLoneSurrogatesOfMessages() {
        Event event = event();
        Request request = Request.newBuilder().setEvent(EventRequest.newBuilder().setEvent(event)).build();
        Response response = Response.newBuilder()
                .setEvent(EventResponse.newBuilder().setSubscriptionId("sub" + (char) 0xd800).setEvent(event))
                .build();
        ProfileMetadata metadata = ProfileMetadata.newBuilder().setName("n" + (char) 0xd800).build();

        assertThat(JsonReader.fromJson(sent(JsonWriter.toJson(request)), Request.newBuilder()), is(request));
        assertThat(JsonReader.fromJson(sent(JsonWriter.toJson(response)), Response.newBuilder()), is(response));
        assertThat(JsonReader.fromJson(sent(JsonWriter.toJson(metadata)), ProfileMetadata.newBuilder()), is(metadata));
    }

    @Test
    void itShouldKeepValidSurrogatePairs() {
        String json = JsonWriter.toJson(Event.newBuilder().setContent("😀").build());

        assertThat(json, containsString("\"content\":\"😀\""));
        assertThat(json, not(containsString("\\ud83d")));
    }

    @Test
    void itShouldReturnOutputWithoutLoneSurrogatesAsIs() {
        String json = "[\"NOTICE\",\"😀\"]";

        assertThat(Json.escapeLoneSurrogates(json), is(sameInstance(json)));
    }

    @Test
    void itShouldEscapeLoneSurrogatesAtTheEnd() {
        assertThat(Json.escapeLoneSurrogates("\"a" + (char) 0xd83d), is("\"a\\ud83d"));
    }
}
