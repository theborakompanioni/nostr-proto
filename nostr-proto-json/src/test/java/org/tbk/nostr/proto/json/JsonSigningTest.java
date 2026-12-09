package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.tbk.nostr.identity.Signer;
import org.tbk.nostr.identity.SimpleSigner;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.TagValue;
import org.tbk.nostr.util.MoreEvents;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

class JsonSigningTest {
    private static final Signer testSigner = SimpleSigner.fromPrivateKeyHex("958c7ed568943914f3763e1034883710d8d33eb2ad20b41b0db7babff50a238e");

    @Test
    void itShouldSerializeSimpleEventForSigning() {
        Event event = newEvent("GM");

        String json = JsonWriter.toJsonForSigning(event);

        assertThat(json, is("""
                [0,"%s",1,1,[],"GM"]""".formatted(testSigner.getPublicKey().value.toHex())));
        assertThat(sha256Hex(json), is(HexFormat.of().formatHex(event.getId().toByteArray())));
    }

    @Test
    void itShouldSerializeEventWithTagsForSigning() {
        Event event = MoreEvents.finalize(testSigner, Event.newBuilder()
                .setCreatedAt(1)
                .setPubkey(pubkey())
                .setKind(1)
                .addTags(TagValue.newBuilder().setName("e").addValues("event-id").build())
                .addTags(TagValue.newBuilder().setName("p").addValues("pubkey-1").addValues("pubkey-2").build())
                .addTags(TagValue.newBuilder().setName("t").build())
                .addTags(TagValue.newBuilder().setName("a").addValues("30023:pubkey:identifier").addValues("relay").build())
                .setContent("GM"));

        assertThat(sha256Hex(JsonWriter.toJsonForSigning(event)), is(HexFormat.of().formatHex(event.getId().toByteArray())));
    }

    @Test
    void itShouldSerializeEventWithSpecialCharactersForSigning() {
        String content = "He said: \"Hello\" \\ backslash\nnewline\ttab\rcarriage return unicode: äöü € 😀";
        Event event = newEvent(content);

        assertThat(sha256Hex(JsonWriter.toJsonForSigning(event)), is(HexFormat.of().formatHex(event.getId().toByteArray())));
    }

    @Test
    void itShouldSerializeEventWithSpecialCharactersInTagsForSigning() {
        Event event = MoreEvents.finalize(testSigner, Event.newBuilder()
                .setCreatedAt(1)
                .setPubkey(pubkey())
                .setKind(1)
                .addTags(TagValue.newBuilder()
                        .setName("t")
                        .addAllValues(List.of("quote\"", "backslash\\", "newline\n", "tab\t", "unicode: äöü 😀"))
                        .build())
                .setContent("GM"));

        assertThat(sha256Hex(JsonWriter.toJsonForSigning(event)), is(HexFormat.of().formatHex(event.getId().toByteArray())));
    }

    @Test
    void itShouldSerializeEventWithEmptyContentAndTagsForSigning() {
        Event event = MoreEvents.finalize(testSigner, Event.newBuilder()
                .setCreatedAt(0)
                .setPubkey(pubkey())
                .setKind(0)
                .setContent(""));

        assertThat(sha256Hex(JsonWriter.toJsonForSigning(event)), is(HexFormat.of().formatHex(event.getId().toByteArray())));
    }

    /**
     * The expected serialization and id were computed with {@code JSON.stringify} in Node.js (as used
     * by nostr-tools), which writes other control characters as lowercase hex escapes (e.g. backslash-{@code u001f}) and
     * everything else verbatim.
     */
    @Test
    void itShouldSerializeControlCharactersForSigningLikeOtherImplementations() {
        String content = "a\u000bb\u001fc\u0000d\n\"\\\r\t\b\f/ü😀\u2028\u007fe"; // escapes keep invisible characters readable
        Event event = Event.newBuilder()
                .setPubkey(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef"))
                .setCreatedAt(1714851835)
                .setKind(1)
                .addTags(TagValue.newBuilder().setName("t").addValues("x\u001a").addValues("y\u000e").build())
                .setContent(content)
                .build();

        String json = JsonWriter.toJsonForSigning(event);

        assertThat(json, is("[0,\"493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef\",1714851835,1,"
                + "[[\"t\",\"x\\u001a\",\"y\\u000e\"]],"
                + "\"a\\u000bb\\u001fc\\u0000d\\n\\\"\\\\\\r\\t\\b\\f/ü😀\u2028\u007fe\"]")); // escapes keep invisible characters readable
        assertThat(sha256Hex(json), is("8e1f82569c86f9c692b3357da40982e1398d3a456e9a2595ba549832d2679cd8"));
    }

    /**
     * Lone surrogates cannot be encoded in UTF-8. The expected serialization and id were computed with
     * {@code JSON.stringify} in Node.js, which writes them as lowercase hex escapes (e.g. backslash-{@code ud800})
     * and keeps valid surrogate pairs verbatim.
     */
    @Test
    void itShouldSerializeLoneSurrogatesForSigningLikeOtherImplementations() {
        Event event = Event.newBuilder()
                .setPubkey(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef"))
                .setCreatedAt(1714851835)
                .setKind(1)
                .addTags(TagValue.newBuilder().setName("t").addValues("x" + (char) 0xdfff).build())
                .setContent("a" + (char) 0xd800 + "b" + (char) 0xdc00 + "c😀" + (char) 0xdbff)
                .build();

        String json = JsonWriter.toJsonForSigning(event);

        assertThat(json, is("[0,\"493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef\",1714851835,1,"
                + "[[\"t\",\"x\\udfff\"]],"
                + "\"a\\ud800b\\udc00c😀\\udbff\"]"));
        assertThat(sha256Hex(json), is("b8066f6ced1714fe598b55bad264193d27476fc9450a9c64cd9355157f657c52"));
    }

    private static Event newEvent(String content) {
        return MoreEvents.finalize(testSigner, Event.newBuilder()
                .setCreatedAt(1)
                .setPubkey(pubkey())
                .setKind(1)
                .setContent(content));
    }

    private static ByteString pubkey() {
        return ByteString.fromHex(testSigner.getPublicKey().value.toHex());
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
