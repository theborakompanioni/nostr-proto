package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.TagValue;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonReaderPartialEventTest {

    private static final String ID = "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e";
    private static final String PUBKEY = "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef";
    private static final String SIG = "0123456789abcdef";

    private static Event.Builder builderWithTag() {
        return Event.newBuilder()
                .setContent("GM")
                .addTags(TagValue.newBuilder().setName("p").addValues("abc").build());
    }

    private static Event.Builder fullBuilder() {
        return builderWithTag()
                .setId(ByteString.fromHex("00"))
                .setPubkey(ByteString.fromHex("11"))
                .setCreatedAt(21)
                .setKind(7)
                .setSig(ByteString.fromHex("22"));
    }

    @Test
    void itShouldReturnGivenBuilder() {
        Event.Builder builder = Event.newBuilder();

        Event.Builder event = JsonReader.fromJsonPartial("{}", builder);

        assertThat(event, is(sameInstance(builder)));
    }

    @Test
    void itShouldKeepAllPropertiesWhenJsonIsEmpty() {
        Event expected = fullBuilder().build();

        Event.Builder event = JsonReader.fromJsonPartial("{}", fullBuilder());

        assertThat(event.build(), is(expected));
    }

    @Test
    void itShouldSetAllPropertiesOnEmptyBuilder() {
        Event.Builder event = JsonReader.fromJsonPartial("""
                {
                  "id" : "%s",
                  "pubkey" : "%s",
                  "created_at" : 1,
                  "kind" : 1,
                  "tags" : [ [ "alt", "reply" ] ],
                  "content" : "GN",
                  "sig" : "%s"
                }
                """.formatted(ID, PUBKEY, SIG), Event.newBuilder());

        assertThat(event.getId(), is(ByteString.fromHex(ID)));
        assertThat(event.getPubkey(), is(ByteString.fromHex(PUBKEY)));
        assertThat(event.getCreatedAt(), is(1L));
        assertThat(event.getKind(), is(1));
        assertThat(event.getTagsCount(), is(1));
        assertThat(event.getTags(0).getName(), is("alt"));
        assertThat(event.getTags(0).getValuesList(), contains("reply"));
        assertThat(event.getContent(), is("GN"));
        assertThat(event.getSig(), is(ByteString.fromHex(SIG)));
    }

    @Test
    void itShouldOnlyOverwritePresentProperties() {
        Event.Builder event = JsonReader.fromJsonPartial("""
                { "kind" : 1, "created_at" : 42 }
                """, fullBuilder());

        assertThat(event.getKind(), is(1));
        assertThat(event.getCreatedAt(), is(42L));

        assertThat(event.getId(), is(ByteString.fromHex("00")));
        assertThat(event.getPubkey(), is(ByteString.fromHex("11")));
        assertThat(event.getContent(), is("GM"));
        assertThat(event.getSig(), is(ByteString.fromHex("22")));
        assertThat(event.getTagsCount(), is(1));
        assertThat(event.getTags(0).getName(), is("p"));
    }

    @Test
    void itShouldKeepPropertiesWhenValuesAreNull() {
        Event expected = fullBuilder().build();

        Event.Builder event = JsonReader.fromJsonPartial("""
                {
                  "id" : null,
                  "pubkey" : null,
                  "created_at" : null,
                  "kind" : null,
                  "tags" : null,
                  "content" : null,
                  "sig" : null
                }
                """, fullBuilder());

        assertThat(event.build(), is(expected));
    }

    @Test
    void itShouldIgnoreUnknownProperties() {
        Event expected = fullBuilder().setContent("GN").build();

        Event.Builder event = JsonReader.fromJsonPartial("""
                { "content" : "GN", "unknown" : "value", "nested" : { "a" : [ 1, 2 ] } }
                """, fullBuilder());

        assertThat(event.build(), is(expected));
    }

    @Test
    void itShouldSetEmptyContent() {
        Event.Builder event = JsonReader.fromJsonPartial("""
                { "content" : "" }
                """, builderWithTag());

        assertThat(event.getContent(), is(""));
    }

    @Test
    void itShouldKeepTagsWhenTagsPropertyIsMissing() {
        Event.Builder event = JsonReader.fromJsonPartial("""
                { "content" : "GN" }
                """, builderWithTag());

        assertThat(event.getContent(), is("GN"));
        assertThat(event.getTagsCount(), is(1));
        assertThat(event.getTags(0).getName(), is("p"));
        assertThat(event.getTags(0).getValuesList(), contains("abc"));
    }

    @Test
    void itShouldKeepTagsWhenTagsPropertyIsNull() {
        Event.Builder event = JsonReader.fromJsonPartial("""
                { "tags" : null }
                """, builderWithTag());

        assertThat(event.getTagsCount(), is(1));
        assertThat(event.getTags(0).getName(), is("p"));
    }

    @Test
    void itShouldKeepTagsWhenTagsPropertyIsEmptyArray() {
        Event.Builder event = JsonReader.fromJsonPartial("""
                { "tags" : [ ] }
                """, builderWithTag());

        assertThat(event.getTagsCount(), is(1));
        assertThat(event.getTags(0).getName(), is("p"));
        assertThat(event.getTags(0).getValuesList(), contains("abc"));
        assertThat(event.getContent(), is("GM"));
    }

    @Test
    void itShouldReplaceTagsWhenTagsPropertyIsPresent() {
        Event.Builder event = JsonReader.fromJsonPartial("""
                { "tags" : [ [ "e", "def", "wss://nostr.example.com" ], [ "alt", "reply" ] ] }
                """, builderWithTag());

        assertThat(event.getTagsCount(), is(2));
        assertThat(event.getTags(0).getName(), is("e"));
        assertThat(event.getTags(0).getValuesList(), contains("def", "wss://nostr.example.com"));
        assertThat(event.getTags(1).getName(), is("alt"));
        assertThat(event.getTags(1).getValuesList(), contains("reply"));
    }

    @Test
    void itShouldReadTagWithoutValues() {
        Event.Builder event = JsonReader.fromJsonPartial("""
                { "tags" : [ [ "t" ] ] }
                """, Event.newBuilder());

        assertThat(event.getTagsCount(), is(1));
        assertThat(event.getTags(0).getName(), is("t"));
        assertThat(event.getTags(0).getValuesList(), is(empty()));
    }

    @Test
    void itShouldFailOnEmptyTag() {
        // NIP-01: a tag is an array of one or more strings; dropping it would change the event id
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJsonPartial("""
                { "tags" : [ [ ], [ "alt", "reply" ] ] }
                """, builderWithTag()));

        assertThat(e.getMessage(), is("Expected 'tags[0]' to contain at least one string"));
    }

    @Test
    void itShouldFailOnInvalidKind() {
        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJsonPartial("""
                { "kind" : "not-a-number" }
                """, Event.newBuilder()));
    }

    @Test
    void itShouldFailOnInvalidCreatedAt() {
        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJsonPartial("""
                { "created_at" : "not-a-number" }
                """, Event.newBuilder()));
    }

    @Test
    void itShouldFailOnInvalidId() {
        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJsonPartial("""
                { "id" : "not-hex" }
                """, Event.newBuilder()));
    }

    @Test
    void itShouldFailOnInvalidPubkey() {
        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJsonPartial("""
                { "pubkey" : "not-hex" }
                """, Event.newBuilder()));
    }

    @Test
    void itShouldFailOnInvalidSig() {
        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJsonPartial("""
                { "sig" : "not-hex" }
                """, Event.newBuilder()));
    }
}
