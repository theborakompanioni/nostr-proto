package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.TagValue;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

class JsonReaderEventTest {

    private static final String ID = "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e";
    private static final String PUBKEY = "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef";
    private static final String SIG = "0123456789abcdef";

    private static final String EVENT_JSON = """
            {
              "id" : "%s",
              "pubkey" : "%s",
              "created_at" : 1,
              "kind" : 1,
              "tags" : [ [ "e", "def", "wss://nostr.example.com" ] ],
              "content" : "GN",
              "sig" : "%s"
            }
            """.formatted(ID, PUBKEY, SIG);

    @Test
    void itShouldReadEventIntoNewBuilder() {
        Event event = JsonReader.fromJson(EVENT_JSON, Event.newBuilder());

        assertThat(event.getId(), is(ByteString.fromHex(ID)));
        assertThat(event.getPubkey(), is(ByteString.fromHex(PUBKEY)));
        assertThat(event.getCreatedAt(), is(1L));
        assertThat(event.getKind(), is(1));
        assertThat(event.getTagsCount(), is(1));
        assertThat(event.getTags(0).getName(), is("e"));
        assertThat(event.getTags(0).getValuesList(), contains("def", "wss://nostr.example.com"));
        assertThat(event.getContent(), is("GN"));
        assertThat(event.getSig(), is(ByteString.fromHex(SIG)));
    }

    @Test
    void itShouldMergeEventIntoExistingBuilder() {
        Event.Builder builder = Event.newBuilder()
                .setId(ByteString.fromHex("00"))
                .setPubkey(ByteString.fromHex("11"))
                .setCreatedAt(21)
                .setKind(7)
                .addTags(TagValue.newBuilder().setName("p").addValues("abc").build())
                .setContent("GM")
                .setSig(ByteString.fromHex("22"));

        Event event = JsonReader.fromJson(EVENT_JSON, builder);

        // properties are overwritten
        assertThat(event.getId(), is(ByteString.fromHex(ID)));
        assertThat(event.getPubkey(), is(ByteString.fromHex(PUBKEY)));
        assertThat(event.getCreatedAt(), is(1L));
        assertThat(event.getKind(), is(1));
        assertThat(event.getContent(), is("GN"));
        assertThat(event.getSig(), is(ByteString.fromHex(SIG)));

        // tags are appended to the existing tags
        assertThat(event.getTagsCount(), is(2));
        assertThat(event.getTags(0).getName(), is("p"));
        assertThat(event.getTags(0).getValuesList(), contains("abc"));
        assertThat(event.getTags(1).getName(), is("e"));
        assertThat(event.getTags(1).getValuesList(), contains("def", "wss://nostr.example.com"));
    }

    @Test
    void itShouldKeepExistingTagsWhenTagsAreEmpty() {
        Event.Builder builder = Event.newBuilder()
                .addTags(TagValue.newBuilder().setName("p").addValues("abc").build());

        Event event = JsonReader.fromJson(EVENT_JSON.replace(
                "[ [ \"e\", \"def\", \"wss://nostr.example.com\" ] ]", "[ ]"), builder);

        assertThat(event.getTagsCount(), is(1));
        assertThat(event.getTags(0).getName(), is("p"));
        assertThat(event.getTags(0).getValuesList(), contains("abc"));
    }
}
