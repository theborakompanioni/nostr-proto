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

import java.util.List;


import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonRequestReaderTest {
    private static final Signer testSigner = SimpleSigner.fromPrivateKeyHex("958c7ed568943914f3763e1034883710d8d33eb2ad20b41b0db7babff50a238e");

    /**
     * Rational: events must be verified anyway, so parsing "invalid" events without exception is fine.
     */
    @Test
    void itShouldReadEventRequest0() {
        Request request = JsonRequestReader.fromJson("""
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
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.EVENT));
        assertThat(request.getEvent(), is(EventRequest.newBuilder()
                .setEvent(MoreEvents.withEventId(Event.newBuilder()
                                .setCreatedAt(1)
                                .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                                .setKind(1)
                                .setContent("GM"))
                        .build())
                .build()));
    }

    @Test
    void itShouldReadEventRequest1() {
        assertThrows(IllegalArgumentException.class, () -> {
            JsonRequestReader.fromJson("""
                    [
                      "EVENT",
                      {}
                    ]
                    """, Request.newBuilder());
        });
    }

    @Test
    void itShouldReadEventRequest2Fail() {
        assertThrows(IllegalArgumentException.class, () -> {
            JsonRequestReader.fromJson("""
                    [
                      "EVENT"
                    ]
                    """, Request.newBuilder());
        });
    }

    @Test
    void itShouldReadReqRequest0Simple() {
        Request request = JsonRequestReader.fromJson("""
                [
                  "REQ",
                  "subscription_id",
                  {
                    "ids": ["5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"]
                  },
                  {
                    "kinds": [1, 2, 21]
                  }
                ]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.REQ));
        assertThat(request.getReq(), is(ReqRequest.newBuilder()
                .setId("subscription_id")
                .addFilters(Filter.newBuilder()
                        .setIds(IdList.newBuilder()
                                .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                        .build())
                .addFilters(Filter.newBuilder()
                        .setKinds(KindList.newBuilder().addAllValues(List.of(1, 2, 21)))
                        .build())
                .build()));
    }

    @Test
    void itShouldReadReqRequest1() {
        Request request = JsonRequestReader.fromJson("""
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
                    "#alt": [ "multi-letter tags are kept, so that no condition is silently dropped" ],
                    "since": 21,
                    "until": 42,
                    "limit": 4294967295,
                    "search": "GM language:en",
                    "unknown_property": "should not end up in the object"
                  }
                ]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.REQ));
        assertThat(request.getReq(), is(ReqRequest.newBuilder()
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
                                .addValues("multi-letter tags are kept, so that no condition is silently dropped"))
                        .setSince(21)
                        .setUntil(42)
                        .setLimit(-1)
                        .setSearch("GM language:en")
                        .build())
                .build()));
    }

    @Test
    void itShouldReadReqRequest2RemoveDuplicatesInsideFilter() {
        Request request = JsonRequestReader.fromJson("""
                [
                  "REQ",
                  "subscription_id",
                  {
                    "ids": [
                        "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36",
                        "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36",
                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"
                    ],
                    "authors": [
                        "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                        "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                        "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"
                    ],
                    "kinds": [ 0, 1, 1, 1, 1, 1, 1 ],
                    "#e": [ "0", "1", "1", "1", "1", "1", "1" ],
                    "#E": [ "0", "2", "2", "2", "2", "2", "2", "2" ],
                    "#Z": [ "0", "test", "test", "test", "test", "test" ],
                    "since": 21,
                    "until": 42,
                    "limit": 4294967295,
                    "search": "GM language:en",
                    "unknown_property": "should not end up in the object"
                  },
                  {
                    "kinds": [1, 2, 21]
                  }
                ]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.REQ));
        assertThat(request.getReq(), is(ReqRequest.newBuilder()
                .setId("subscription_id")
                .addFilters(Filter.newBuilder()
                        .setIds(IdList.newBuilder()
                                .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"))
                                .addValues(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e")))
                        .setAuthors(IdList.newBuilder()
                                .addValues(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef"))
                                .addValues(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e")))
                        .setKinds(KindList.newBuilder().addAllValues(List.of(0, 1)))
                        .addTags(MoreTags.filter(IndexedTag.e, "0", "1"))
                        .addTags(MoreTags.filter(IndexedTag.E, "0", "2"))
                        .addTags(MoreTags.filter(IndexedTag.Z, "0", "test"))
                        .setSince(21)
                        .setUntil(42)
                        .setLimit(-1)
                        .setSearch("GM language:en")
                        .build())
                .addFilters(Filter.newBuilder()
                        .setKinds(KindList.newBuilder().addAllValues(List.of(1, 2, 21)))
                        .build())
                .build()));
    }

    @Test
    void itShouldReadReqRequest3() {
        Request request = JsonRequestReader.fromJson("""
                [
                  "REQ",
                  "subscription_id",
                  {}
                ]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.REQ));
        assertThat(request.getReq(), is(ReqRequest.newBuilder()
                .setId("subscription_id")
                .addFilters(Filter.newBuilder().build())
                .build()));
    }

    @Test
    void itShouldReadReqRequest4RemoveDuplicateFilters() {
        Request request = JsonRequestReader.fromJson("""
                [
                  "REQ",
                  "subscription_id",
                  {}, {}, {},
                  {
                    "kinds": [1, 2, 21]
                  },
                  {
                    "search": "GM"
                  },
                  {
                    "ids": [
                      "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"
                    ]
                  },
                  {
                    "ids": [
                      "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36",
                      "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36",
                      "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"
                    ]
                  },
                  {
                    "search": "GM"
                  },
                  {
                    "kinds": [1, 2, 21]
                  },
                  {}, {}, {}
                ]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.REQ));
        assertThat(request.getReq(), is(ReqRequest.newBuilder()
                .setId("subscription_id")
                .addFilters(Filter.newBuilder().build())
                .addFilters(Filter.newBuilder()
                        .setKinds(KindList.newBuilder().addAllValues(List.of(1, 2, 21)))
                        .build())
                .addFilters(Filter.newBuilder()
                        .setSearch("GM")
                        .build())
                .addFilters(Filter.newBuilder()
                        .setIds(IdList.newBuilder()
                                .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                        .build())
                .build()));
    }

    @Test
    void itShouldReadReqRequestWithoutFilters() {
        // structurally valid; whether a relay accepts it is up to the relay
        Request request = JsonRequestReader.fromJson("""
                [
                  "REQ",
                  "subscription_id"
                ]
                """, Request.newBuilder());

        assertThat(request, is(Request.newBuilder()
                .setReq(ReqRequest.newBuilder().setId("subscription_id"))
                .build()));
    }

    @Test
    void itShouldReadCloseRequest0() {
        Request request = JsonRequestReader.fromJson("""
                [
                  "CLOSE",
                  "subscription_id"
                ]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.CLOSE));
        assertThat(request.getClose(), is(CloseRequest.newBuilder()
                .setId("subscription_id")
                .build()));
    }

    @Test
    void itShouldReadCountRequest0() {
        Request request = JsonRequestReader.fromJson("""
                [
                  "COUNT",
                  "subscription_id",
                  {
                    "ids": ["5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"]
                  }
                ]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.COUNT));
        assertThat(request.getCount(), is(CountRequest.newBuilder()
                .setId("subscription_id")
                .addFilters(Filter.newBuilder()
                        .setIds(IdList.newBuilder()
                                .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                        .build())
                .build()));
    }

    @Test
    void itShouldReadCountRequest1WithMultipleFilters() {
        Request request = JsonRequestReader.fromJson("""
                [
                  "COUNT",
                  "subscription_id",
                  {
                    "ids": ["5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36"]
                  },
                  {
                    "kinds": [1, 2, 21]
                  },
                  {
                    "kinds": [1, 2, 21]
                  }
                ]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.COUNT));
        assertThat(request.getCount(), is(CountRequest.newBuilder()
                .setId("subscription_id")
                .addFilters(Filter.newBuilder()
                        .setIds(IdList.newBuilder()
                                .addValues(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")))
                        .build())
                .addFilters(Filter.newBuilder()
                        .setKinds(KindList.newBuilder().addAllValues(List.of(1, 2, 21)))
                        .build())
                .build()));
    }

    @Test
    void itShouldReadAuthRequest0() {
        Request request = JsonRequestReader.fromJson("""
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
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.AUTH));
        assertThat(request.getAuth(), is(AuthRequest.newBuilder()
                .setEvent(MoreEvents.withEventId(Event.newBuilder()
                                .setCreatedAt(1)
                                .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                                .setKind(Kinds.kindClientAuthentication.getValue())
                                .addTags(MoreTags.named("relay", "wss://relay.example.com/"))
                                .addTags(MoreTags.named("challenge", "challengestringhere"))
                        )
                        .build())
                .build()));
    }

    @Test
    void itShouldFailToParseMalformedJson() {
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("", Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("not json", Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("[", Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("{}", Request.newBuilder()));
    }

    @Test
    void itShouldFailToParseRequestWithInvalidCommand() {
        assertThrows(IllegalArgumentException.class, () -> JsonRequestReader.fromJson("[\"FOO\"]", Request.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonRequestReader.fromJson("[1]", Request.newBuilder()));
    }

    @Test
    void itShouldFailToParseRequestWithDuplicateKeys() {
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("""
                [
                  "EVENT",
                  {
                    "id": "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                    "id": "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                    "pubkey": "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                    "created_at": 1,
                    "kind": 1,
                    "tags": [ ],
                    "content": "GM",
                    "sig": ""
                  }
                ]
                """, Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("""
                [
                  "REQ",
                  "subscription_id",
                  {
                    "kinds": [1],
                    "kinds": [2]
                  }
                ]
                """, Request.newBuilder()));
    }

    @Test
    void itShouldFailToParseRequestsWithMissingArguments() {
        assertThrows(IllegalArgumentException.class, () -> JsonRequestReader.fromJson("[\"CLOSE\"]", Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("[\"COUNT\"]", Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("[\"REQ\"]", Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("[\"EVENT\"]", Request.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonRequestReader.fromJson("[\"AUTH\"]", Request.newBuilder()));
    }

    @Test
    void itShouldFailToParseFilterWithInvalidValues() {
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("""
                ["REQ", "subscription_id", {"kinds": ["not-a-number"]}]
                """, Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("""
                ["REQ", "subscription_id", {"ids": ["not-hex"]}]
                """, Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("""
                ["REQ", "subscription_id", {"since": "not-a-number"}]
                """, Request.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonRequestReader.fromJson("""
                ["REQ", "subscription_id", {"limit": "not-a-number"}]
                """, Request.newBuilder()));
    }

    @Test
    void itShouldRejectTrailingContent() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonRequestReader.fromJson("""
                ["CLOSE", "subscription_id"] trailing
                """, Request.newBuilder()));

        assertThat(exception.getMessage(), is("Unexpected trailing content"));
    }

    @Test
    void itShouldAllowTrailingWhitespace() {
        Request request = JsonRequestReader.fromJson("[ \"CLOSE\", \"subscription_id\" ] \t\r\n", Request.newBuilder());

        assertThat(request.getClose().getId(), is("subscription_id"));
    }

    @Test
    void itShouldIgnoreBracketsInsideStrings() {
        Request request = JsonRequestReader.fromJson("""
                ["REQ", "subscription_id", {"search": "] }"}]
                """, Request.newBuilder());

        assertThat(request.getReq().getFilters(0).getSearch(), is("] }"));
    }

    @Test
    void itShouldFailToParseNonObjectFilter() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonRequestReader.fromJson("""
                ["REQ", "subscription_id", "not-an-object"]
                """, Request.newBuilder()));

        assertThat(exception.getMessage(), is("Expected filter to be a JSON object"));
    }

    @Test
    void itShouldFailToParseFilterWithNonArrayLists() {
        for (String property : List.of("ids", "authors", "kinds", "#e")) {
            for (String value : List.of("\"not-an-array\"", "1", "true", "{}")) {
                IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonRequestReader.fromJson("""
                        ["REQ", "subscription_id", { "%s": %s }]
                        """.formatted(property, value), Request.newBuilder()));

                assertThat(exception.getMessage(), is("Expected property '%s' to be an array".formatted(property)));
            }
        }
    }

    @Test
    void itShouldFailToParseNonObjectEvent() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonRequestReader.fromJson("""
                ["EVENT", "not-an-object"]
                """, Request.newBuilder()));

        assertThat(exception.getMessage(), is("Expected event to be a JSON object"));
    }

    @Test
    void itShouldReadRequestViaJsonReader() {
        Request request = JsonReader.fromJson("""
                ["CLOSE", "subscription_id"]
                """, Request.newBuilder());

        assertThat(request.getKindCase(), is(Request.KindCase.CLOSE));
        assertThat(request.getClose().getId(), is("subscription_id"));
    }

    @Test
    void itShouldFailToParseEmptyRequest() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson("[]", Request.newBuilder()));

        assertThat(e.getMessage(), is("Missing message type"));
    }

    @Test
    void itShouldFailToParseRequestWithKindNotSetCommand() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson("[\"KIND_NOT_SET\"]", Request.newBuilder()));

        assertThat(e.getMessage(), is("Unknown message type 'KIND_NOT_SET'"));
    }

    @Test
    void itShouldReadEmptyListsOfFilterAsPresent() {
        // NIP-01: "An empty list MUST NOT be treated as if the attribute were absent."
        Request request = JsonReader.fromJson("""
                ["REQ", "subscription_id", {"ids": [], "authors": [], "kinds": []}, {"ids": null, "kinds": [1]}]
                """, Request.newBuilder());

        Filter empty = request.getReq().getFilters(0);
        assertThat(empty.hasIds() && empty.hasAuthors() && empty.hasKinds(), is(true));
        assertThat(empty, is(Filter.newBuilder()
                .setIds(IdList.getDefaultInstance())
                .setAuthors(IdList.getDefaultInstance())
                .setKinds(KindList.getDefaultInstance())
                .build()));

        // a null or missing list is absent
        Filter absent = request.getReq().getFilters(1);
        assertThat(absent.hasIds() || absent.hasAuthors(), is(false));
        assertThat(absent, is(Filter.newBuilder()
                .setKinds(KindList.newBuilder().addValues(1))
                .build()));
    }

    @Test
    void itShouldTreatNullTagFilterAsAbsent() {
        Request request = JsonReader.fromJson("""
                ["REQ", "subscription_id", {"#e": null, "kinds": [1]}]
                """, Request.newBuilder());

        assertThat(request.getReq().getFilters(0), is(Filter.newBuilder().setKinds(KindList.newBuilder().addValues(1)).build()));
    }
}
