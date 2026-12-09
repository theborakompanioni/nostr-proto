package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.tbk.nostr.base.IndexedTag;
import org.tbk.nostr.base.Kinds;
import org.tbk.nostr.identity.Signer;
import org.tbk.nostr.identity.SimpleSigner;
import org.tbk.nostr.proto.*;
import org.tbk.nostr.util.MoreEvents;
import org.tbk.nostr.util.MoreTags;
import tools.jackson.jr.ob.JSON;

import java.net.URI;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonRequestWriterTest {
    private static final Signer testSigner = SimpleSigner.fromPrivateKeyHex("958c7ed568943914f3763e1034883710d8d33eb2ad20b41b0db7babff50a238e");

    @Test
    void itShouldWriteEventRequest0() {
        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setEvent(EventRequest.newBuilder()
                        .setEvent(MoreEvents.withEventId(Event.newBuilder()
                                        .setCreatedAt(1)
                                        .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                                        .setKind(1)
                                        .setContent("GM"))
                                .build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "EVENT",
                  {
                    "id" : "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                    "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                    "created_at" : 1,
                    "kind" : 1,
                    "tags" : [ ],
                    "content" : "GM",
                    "sig" : ""
                  }
                ]
                """)));
    }

    @Test
    void itShouldWriteEventRequest1() {
        Event event = MoreEvents.finalize(testSigner, Event.newBuilder()
                .setCreatedAt(1)
                .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                .setKind(1)
                .setContent("GM"));

        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setEvent(EventRequest.newBuilder()
                        .setEvent(event)
                        .build())
                .build());

        String sig = HexFormat.of().formatHex(event.getSig().toByteArray());
        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "EVENT",
                  {
                    "id" : "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                    "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                    "created_at" : 1,
                    "kind" : 1,
                    "tags" : [ ],
                    "content" : "GM",
                    "sig" : "%s"
                  }
                ]
                """.formatted(sig))));
    }

    @Test
    void itShouldWriteReqRequest0() {
        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setReq(ReqRequest.newBuilder()
                        .setId("subscription_id")
                        .addFilters(Filter.newBuilder()
                                .setIds(IdList.newBuilder()
                                        .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                                .build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "REQ",
                  "subscription_id",
                  {
                    "ids": ["5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"]
                  }
                ]
                """)));
    }

    @Test
    void itShouldWriteReqRequest1() {
        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setReq(ReqRequest.newBuilder()
                        .setId("subscription_id")
                        .addFilters(Filter.newBuilder()
                                .setAuthors(IdList.newBuilder()
                                        .addValues(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef")))
                                .setLimit(21)
                                .build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "REQ",
                  "subscription_id",
                  {
                    "authors": ["493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef"],
                    "limit": 21
                  }
                ]
                """)));
    }

    @Test
    void itShouldWriteReqRequest2SkipUnnecessaryValues() {
        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setReq(ReqRequest.newBuilder()
                        .setId("subscription_id")
                        .addFilters(Filter.newBuilder()
                                .setAuthors(IdList.newBuilder()
                                        .addValues(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef")))
                                .addTags(TagFilter.newBuilder()
                                        .setName("")
                                        .addValues("tag filters without a name are not serialized")
                                        .build())
                                .setSearch("")
                                .build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "REQ",
                  "subscription_id",
                  {
                    "authors": ["493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef"]
                  }
                ]
                """)));
    }

    @Test
    void itShouldWriteReqRequest3() {
        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setReq(ReqRequest.newBuilder()
                        .setId("subscription_id")
                        .addFilters(Filter.newBuilder()
                                .setIds(IdList.newBuilder()
                                        .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"))
                                        .addValues(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e")))
                                .setAuthors(IdList.newBuilder()
                                        .addValues(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef"))
                                        .addValues(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e")))
                                .setKinds(KindList.newBuilder().addAllValues(List.of(-1, 0, 1, 21)))
                                .addTags(MoreTags.filter(IndexedTag.e,
                                        "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36",
                                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"
                                ))
                                .addTags(MoreTags.filter(IndexedTag.p,
                                        "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"
                                ))
                                .addTags(MoreTags.filter(IndexedTag.a,
                                        "30023:f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca:abcd",
                                        "12345:f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca:test"
                                ))
                                .addTags(MoreTags.filter(IndexedTag.Z, "test"))
                                .addTags(TagFilter.newBuilder()
                                        .setName("alt")
                                        .addValues("multi-letter tags are written as well")
                                        .build())
                                .setSince(21)
                                .setUntil(42)
                                .setLimit(1)
                                .setSearch("GM language:en")
                                .build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "REQ",
                  "subscription_id",
                  {
                    "ids": [
                        "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36",
                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"
                    ],
                    "authors": [
                        "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"
                    ],
                    "kinds": [ 4294967295, 0, 1, 21 ],
                    "#e": [
                        "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36",
                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"
                    ],
                    "#p": [
                        "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"
                    ],
                    "#a": [
                        "30023:f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca:abcd",
                        "12345:f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca:test"
                    ],
                    "#Z": [ "test" ],
                    "#alt": [ "multi-letter tags are written as well" ],
                    "since": 21,
                    "until": 42,
                    "limit": 1,
                    "search": "GM language:en"
                  }
                ]
                """)));
    }

    @Test
    void itShouldWriteCloseRequest0() {
        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setClose(CloseRequest.newBuilder()
                        .setId("subscription_id")
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "CLOSE",
                  "subscription_id"
                ]
                """)));
    }

    @Test
    void itShouldWriteCountRequest0() {
        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setCount(CountRequest.newBuilder()
                        .setId("subscription_id")
                        .addFilters(Filter.newBuilder()
                                .setIds(IdList.newBuilder()
                                        .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                                .build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "COUNT",
                  "subscription_id",
                  {
                    "ids": ["5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"]
                  }
                ]
                """)));
    }

    @Test
    void itShouldWriteAuthRequest0() {
        String json = JsonRequestWriter.toJson(Request.newBuilder()
                .setAuth(AuthRequest.newBuilder()
                        .setEvent(MoreEvents.withEventId(Event.newBuilder()
                                        .setCreatedAt(1)
                                        .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                                        .setKind(Kinds.kindClientAuthentication.getValue())
                                        .addTags(MoreTags.named("relay", "wss://relay.example.com/"))
                                        .addTags(MoreTags.named("challenge", "challengestringhere"))
                                )
                                .build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "AUTH",
                  {
                    "id": "54510202f7e5bae8726048933a1d9833c0b865b5a306d311ed7f572a2bb66ba2",
                    "pubkey": "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                    "created_at" : 1,
                    "kind": 22242,
                    "tags": [
                      ["relay", "wss://relay.example.com/"],
                      ["challenge", "challengestringhere"]
                    ],
                    "content": "",
                    "sig": ""
                  }
                ]
                """)));
    }

    @Test
    void itShouldWriteEvent0() {
        String json = JsonRequestWriter.toJson(MoreEvents.withEventId(Event.newBuilder()
                        .setCreatedAt(1)
                        .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                        .setKind(1)
                        .setContent("GM"))
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "id" : "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                  "created_at" : 1,
                  "kind" : 1,
                  "tags" : [ ],
                  "content" : "GM",
                  "sig" : ""
                }
                """)));
    }

    @Test
    void itShouldWriteEvent1() {
        Event.Builder partialEvent = MoreEvents.withEventId(Event.newBuilder()
                .setCreatedAt(1)
                .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                .setKind(1)
                .addTags(MoreTags.e("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", "wss://nostr.example.com"))
                .addTags(MoreTags.p("f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca"))
                .addTags(MoreTags.named("a", "30023:f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca:abcd", "wss://nostr.example.com"))
                .addTags(MoreTags.named("alt", "reply"))
                .setContent("GM"));

        String json = JsonRequestWriter.toJson(partialEvent.build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "id" : "5367ab9adc5c62d3fdbf9dd1d00807c921531db9925f906bf73b33afdf7f28dd",
                  "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                  "created_at" : 1,
                  "kind" : 1,
                  "tags" : [
                    [ "e", "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", "wss://nostr.example.com" ],
                    [ "p", "f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca" ],
                    [ "a", "30023:f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca:abcd", "wss://nostr.example.com" ],
                    [ "alt", "reply" ]
                  ],
                  "content" : "GM",
                  "sig" : ""
                }
                """)));
    }

    @Test
    void itShouldWriteEvent2WithMultipleDuplicateTags() {
        Event.Builder partialEvent = MoreEvents.withEventId(Event.newBuilder()
                .setCreatedAt(1)
                .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                .setKind(1)
                .addTags(MoreTags.e("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", "wss://nostr.example.com", "root"))
                .addTags(MoreTags.e("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", "wss://nostr.example.com", ""))
                .addTags(MoreTags.e("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", "wss://nostr.example.com"))
                .addTags(MoreTags.e("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"))
                .addTags(MoreTags.e("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"))
                .addTags(MoreTags.e("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"))
                .setContent("GM"));

        String json = JsonRequestWriter.toJson(partialEvent.build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "id" : "a967de9634c1ae242e066ed421ff7de537608e3e8d34d982b363f30979267c50",
                  "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                  "created_at" : 1,
                  "kind" : 1,
                  "tags" : [
                    [ "e", "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", "wss://nostr.example.com", "root" ],
                    [ "e", "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", "wss://nostr.example.com", "" ],
                    [ "e", "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", "wss://nostr.example.com" ],
                    [ "e", "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36" ],
                    [ "e", "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36" ],
                    [ "e", "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36" ]
                  ],
                  "content" : "GM",
                  "sig" : ""
                }
                """)));
    }

    @Test
    void itShouldWriteFilter0() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .setIds(IdList.newBuilder()
                        .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "ids": ["5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"]
                }
                """)));
    }

    @Test
    void itShouldWriteFilter1() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .setAuthors(IdList.newBuilder()
                        .addValues(ByteString.fromHex("f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca")))
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "authors": ["f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca"]
                }
                """)));
    }

    @Test
    void itShouldWriteFilter2() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .setSince(1)
                .setUntil(21)
                .setLimit(42)
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "since": 1,
                  "until": 21,
                  "limit": 42
                }
                """)));
    }

    /**
     * Not sure if it should be possible to serialize an empty filter.
     * Currently, it is safe to assume, users know what they are doing.
     */
    @Test
    void itShouldWriteFilter3Empty() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder().build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("{}")));
    }

    @Test
    void itShouldWriteFilter4() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .addTags(MoreTags.filter(MoreTags.e("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                .addTags(MoreTags.filter(MoreTags.p("f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca")))
                .addTags(MoreTags.filter(MoreTags.named("a", "30023:f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca:abcd")))
                .addTags(TagFilter.newBuilder()
                        .setName("alt")  // not an indexed (single-letter) tag, but written anyway
                        .addValues("reply")
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "#e": ["5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"],
                  "#p": ["f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca"],
                  "#a": ["30023:f7234bd4c1394dda46d09f35bd384dd30cc552ad5541990f98844fb06676e9ca:abcd"],
                  "#alt": ["reply"]
                }
                """)));
    }

    @Test
    void itShouldWriteFilter5() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .addTags(MoreTags.filter(IndexedTag.e, "e0", "e1"))
                .addTags(MoreTags.filter(IndexedTag.e, "e2"))
                .addTags(MoreTags.filter(IndexedTag.p, "p0", "p1"))
                .addTags(MoreTags.filter(IndexedTag.p, "p2"))
                .addTags(MoreTags.filter(IndexedTag.Z, "Z0", "Z1"))
                .addTags(MoreTags.filter(IndexedTag.Z, "Z3"))
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "#e": ["e0", "e1", "e2"],
                  "#p": ["p0", "p1", "p2"],
                  "#Z": ["Z0", "Z1", "Z3"]
                }
                """)));
    }

    @Test
    void itShouldWriteEventPropertiesInDeterministicOrder() {
        String json = JsonRequestWriter.toJson(MoreEvents.withEventId(Event.newBuilder()
                        .setCreatedAt(1)
                        .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                        .setKind(1)
                        .setContent("GM"))
                .build());

        assertPropertyOrder(json, "id", "pubkey", "created_at", "kind", "tags", "content", "sig");
    }

    @Test
    void itShouldWriteFilterPropertiesAndTagValuesInDeterministicOrder() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .setIds(IdList.newBuilder()
                        .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                .setAuthors(IdList.newBuilder()
                        .addValues(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef")))
                .setKinds(KindList.newBuilder().addAllValues(List.of(1)))
                .addTags(MoreTags.filter(IndexedTag.e, "e2", "e1"))
                .addTags(MoreTags.filter(IndexedTag.p, "p1", "p0"))
                .addTags(MoreTags.filter(IndexedTag.Z, "Z1", "Z0"))
                .setSince(1)
                .setUntil(2)
                .setLimit(3)
                .setSearch("GM")
                .build());

        assertPropertyOrder(json, "ids", "authors", "kinds", "#e", "#p", "#Z", "since", "until", "limit", "search");

        Map<String, Object> map = JSON.std
                .with(JSON.Feature.PRESERVE_FIELD_ORDERING)
                .mapFrom(json);
        assertThat(map.get("#e"), is(List.of("e2", "e1")));
        assertThat(map.get("#p"), is(List.of("p1", "p0")));
        assertThat(map.get("#Z"), is(List.of("Z1", "Z0")));
    }

    private static void assertPropertyOrder(String json, String... propertyNames) {
        int previousIndex = -1;
        for (String propertyName : propertyNames) {
            int currentIndex = json.indexOf("\"%s\"".formatted(propertyName));
            assertThat("Expected property '%s' in: %s".formatted(propertyName, json), currentIndex, greaterThan(previousIndex));
            previousIndex = currentIndex;
        }
    }

    @Test
    void itShouldWriteMetadata0() {
        String json = JsonProfileMetadata.toJson(ProfileMetadata.newBuilder()
                .setName("name")
                .setAbout("about")
                .setPicture(URI.create("https://www.example.com/example.png").toString())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "name": "name",
                  "about": "about",
                  "picture": "https://www.example.com/example.png"
                }
                """)));
    }

    @Test
    void itShouldWriteMetadata1() {
        String json = JsonProfileMetadata.toJson(ProfileMetadata.newBuilder()
                .setName("name")
                .setAbout("about")
                .setPicture(URI.create("https://www.example.com/picture.png").toString())
                .setDisplayName("display name")
                .setWebsite(URI.create("https://www.example.com/").toString())
                .setBanner(URI.create("https://www.example.com/banner.png").toString())
                .setBot(true)
                .setNip05("nip05@example.com")
                .setLud16("lud16@example.com")
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                {
                  "name": "name",
                  "about": "about",
                  "picture": "https://www.example.com/picture.png",
                  "display_name": "display name",
                  "website": "https://www.example.com/",
                  "banner": "https://www.example.com/banner.png",
                  "bot": true,
                  "nip05": "nip05@example.com",
                  "lud16": "lud16@example.com"
                }
                """)));
    }

    @Test
    void itShouldWriteRequestViaJsonWriter() {
        String json = JsonWriter.toJson(Request.newBuilder()
                .setClose(CloseRequest.newBuilder().setId("subscription_id").build())
                .build());

        assertThat(json, is("[\"CLOSE\",\"subscription_id\"]"));
    }

    @Test
    void itShouldWriteMetadataViaJsonWriter() {
        String json = JsonWriter.toJson(ProfileMetadata.newBuilder()
                .setName("name")
                .setBot(true)
                .build());

        assertThat(json, is("{\"name\":\"name\",\"bot\":true}"));
    }

    @Test
    void itShouldWriteEmptyMetadataAsEmptyObject() {
        String json = JsonWriter.toJson(ProfileMetadata.newBuilder()
                .setName("")
                .setBot(false)
                .build());

        assertThat(json, is("{}"));
    }

    @Test
    void itShouldFailToWriteRequestWithoutKind() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonWriter.toJson(Request.newBuilder().build()));

        assertThat(e.getMessage(), is("Kind not set"));
    }

    @Test
    void itShouldWriteReqAndCountRequestsWithoutFilters() {
        // writing is permissive, e.g. to test how a relay handles such messages
        String req = JsonWriter.toJson(Request.newBuilder()
                .setReq(ReqRequest.newBuilder().setId("subscription_id"))
                .build());
        String count = JsonWriter.toJson(Request.newBuilder()
                .setCount(CountRequest.newBuilder().setId("subscription_id"))
                .build());

        assertThat(req, is("[\"REQ\",\"subscription_id\"]"));
        assertThat(count, is("[\"COUNT\",\"subscription_id\"]"));
        assertThat(JsonWriter.toJson(JsonReader.fromJson(req, Request.newBuilder())), is(req));
        assertThat(JsonWriter.toJson(JsonReader.fromJson(count, Request.newBuilder())), is(count));
    }

    @Test
    void itShouldWriteExplicitZeroValuesOfFilter() {
        // NIP-01: "When `limit` is zero, the relay MUST NOT return stored events for that filter."
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .setSince(0)
                .setUntil(0)
                .setLimit(0)
                .build());

        assertThat(json, is("{\"since\":0,\"until\":0,\"limit\":0}"));
    }

    @Test
    void itShouldPreserveExplicitZeroValuesOfFilterWhenReadAndWritten() {
        for (String filter : new String[]{"{\"since\":0}", "{\"until\":0}", "{\"limit\":0}"}) {
            Request request = JsonReader.fromJson("[\"REQ\",\"subscription_id\",%s]".formatted(filter), Request.newBuilder());

            assertThat(JsonWriter.toJson(request), is("[\"REQ\",\"subscription_id\",%s]".formatted(filter)));
        }
    }

    @Test
    void itShouldWriteEmptyListsOfFilter() {
        // NIP-01: "An empty list MUST NOT be treated as if the attribute were absent."
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .setIds(IdList.getDefaultInstance())
                .setAuthors(IdList.getDefaultInstance())
                .setKinds(KindList.getDefaultInstance())
                .build());

        assertThat(json, is("{\"ids\":[],\"authors\":[],\"kinds\":[]}"));
    }

    @Test
    void itShouldOmitUnsetListsOfFilter() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .setKinds(KindList.newBuilder().addValues(1))
                .build());

        assertThat(json, is("{\"kinds\":[1]}"));
    }

    @Test
    void itShouldPreserveEmptyListsOfFilterWhenReadAndWritten() {
        for (String filter : new String[]{"{\"ids\":[]}", "{\"authors\":[]}", "{\"kinds\":[]}", "{\"#e\":[]}"}) {
            Request request = JsonReader.fromJson("[\"REQ\",\"subscription_id\",%s]".formatted(filter), Request.newBuilder());

            assertThat(JsonWriter.toJson(request), is("[\"REQ\",\"subscription_id\",%s]".formatted(filter)));
        }
    }

    @Test
    void itShouldWriteMultiLetterTagFilters() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .addTags(TagFilter.newBuilder().setName("alt").addValues("reply"))
                .build());

        assertThat(json, is("{\"#alt\":[\"reply\"]}"));
    }

    /**
     * Documents the current behavior: JSON has one {@code #<name>} property per tag name, so tag
     * filters with the same name are written as one list of their distinct values, which matches
     * any of them (OR) instead of all of them (AND).
     */
    @Test
    void itShouldMergeTagFiltersWithTheSameNameWhenWriting() {
        String json = JsonRequestWriter.toJson(Filter.newBuilder()
                .addTags(TagFilter.newBuilder().setName("t").addValues("a").addValues("b"))
                .addTags(TagFilter.newBuilder().setName("p").addValues("c"))
                .addTags(TagFilter.newBuilder().setName("t").addValues("b").addValues("d"))
                .build());

        assertThat(json, is("{\"#t\":[\"a\",\"b\",\"d\"],\"#p\":[\"c\"]}"));
    }

    @Test
    void itShouldWriteMetadataWithBirthday() {
        String json = JsonWriter.toJson(ProfileMetadata.newBuilder()
                .setName("name")
                .setBirthday(Birthday.newBuilder().setYear(1990).setMonth(1).setDay(31))
                .build());

        assertThat(json, is("{\"name\":\"name\",\"birthday\":{\"year\":1990,\"month\":1,\"day\":31}}"));
    }

    @Test
    void itShouldWriteMetadataWithPartialBirthday() {
        String json = JsonWriter.toJson(ProfileMetadata.newBuilder()
                .setBirthday(Birthday.newBuilder().setMonth(12).setDay(24))
                .build());

        assertThat(json, is("{\"birthday\":{\"month\":12,\"day\":24}}"));
    }

    @Test
    void itShouldRoundTripMetadataWithBirthday() {
        String json = "{\"name\":\"name\",\"birthday\":{\"year\":0,\"day\":1}}";

        assertThat(JsonWriter.toJson(JsonReader.fromJson(json, ProfileMetadata.newBuilder())), is(json));
    }

    @Test
    void itShouldWriteBirthdayPartsAsUnsignedNumbers() {
        // uint32 like the other unsigned numbers, e.g. kinds and limit
        String json = JsonWriter.toJson(ProfileMetadata.newBuilder()
                .setBirthday(Birthday.newBuilder().setYear(-1).setMonth(Integer.MIN_VALUE))
                .build());

        assertThat(json, is("{\"birthday\":{\"year\":4294967295,\"month\":2147483648}}"));
    }
}
