package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.tbk.nostr.proto.*;

import java.net.URI;


import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonResponseReaderTest {

    @Test
    void itShouldParseEventResponse0() {
        Response res = JsonReader.fromJson("""
                [ "EVENT", "subscription_id", {
                  "id" : "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                  "created_at" : 1,
                  "kind" : 1,
                  "tags" : [ ],
                  "content" : "GM",
                  "sig" : ""
                } ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.EVENT));
        assertThat(res.getEvent(), is(notNullValue()));

        EventResponse eventResponse = res.getEvent();
        assertThat(eventResponse.getSubscriptionId(), is("subscription_id"));

        Event event = eventResponse.getEvent();
        assertThat(event.getId(), is(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e")));
        assertThat(event.getPubkey(), is(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef")));
        assertThat(event.getKind(), is(1));
        assertThat(event.getContent(), is("GM"));
        assertThat(event.getSig(), is(ByteString.EMPTY));
    }

    @Test
    void itShouldParseEventResponse1() {
        Response res = JsonReader.fromJson("""
                [ "EVENT", "subscription_id", {
                  "id" : "be5ef9d88cdc0a935e805894fb0feee59d048a6671d750d45ebd5de58a021763",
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
                } ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.EVENT));
        assertThat(res.getEvent(), is(notNullValue()));

        EventResponse eventResponse = res.getEvent();
        assertThat(eventResponse.getSubscriptionId(), is("subscription_id"));

        Event event = eventResponse.getEvent();
        assertThat(event.getId(), is(ByteString.fromHex("be5ef9d88cdc0a935e805894fb0feee59d048a6671d750d45ebd5de58a021763")));
        assertThat(event.getPubkey(), is(ByteString.fromHex("493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef")));
        assertThat(event.getKind(), is(1));
        assertThat(event.getContent(), is("GM"));
        assertThat(event.getSig(), is(ByteString.EMPTY));
    }

    @Test
    void itShouldFailToParseEmptyEvent() {
        assertThrows(IllegalArgumentException.class, () -> {
            JsonReader.fromJson("{}", Event.newBuilder());
        });
    }


    @Test
    void itShouldParseEventWithEmptyFields() {
        Event event = JsonReader.fromJson("""
                {
                  "id" : "",
                  "pubkey" : "",
                  "created_at" : 0,
                  "kind" : 0,
                  "tags" : [ ],
                  "content" : "",
                  "sig" : ""
                }
                """, Event.newBuilder());

        assertThat(event.getId(), is(ByteString.EMPTY));
    }

    @Test
    void itShouldParseEventWithEmptyId() {
        Event event = JsonReader.fromJson("""
                {
                  "id" : "",
                  "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                  "created_at" : 1,
                  "kind" : 1,
                  "tags" : [ ],
                  "content" : "GM",
                  "sig" : ""
                }
                """, Event.newBuilder());

        assertThat(event.getId(), is(ByteString.EMPTY));
    }

    @Test
    void itShouldParseEventWithInvalidId() {
        Event event = JsonReader.fromJson("""
                {
                  "id" : "c0ffeebabe",
                  "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                  "created_at" : 1,
                  "kind" : 1,
                  "tags" : [ ],
                  "content" : "GM",
                  "sig" : ""
                }
                """, Event.newBuilder());

        assertThat(event.getId(), is(ByteString.fromHex("c0ffeebabe")));
    }

    @Test
    void itShouldParseEventWithInvalidPubkey() {
        Event event = JsonReader.fromJson("""
                {
                  "id" : "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  "pubkey" : "c0ffeebabe",
                  "created_at" : 1,
                  "kind" : 1,
                  "tags" : [ ],
                  "content" : "GM",
                  "sig" : ""
                }
                """, Event.newBuilder());

        assertThat(event.getPubkey(), is(ByteString.fromHex("c0ffeebabe")));
    }

    @Test
    void itShouldFailToParseEventWithProperty() {
        assertThrows(IllegalArgumentException.class, () -> {
            JsonReader.fromJson("""
                    {
                      "id" : "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                      "pubkey" : "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                      "created_at" : 1,
                      "kind" : 1,
                      "tags" : [ ],
                      "sig" : ""
                    }
                    """, Event.newBuilder());
        });
    }

    @Test
    void itShouldParseNoticeResponse() {
        Response res = JsonReader.fromJson("""
                [ "NOTICE", "message" ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.NOTICE));
        assertThat(res.getNotice(), is(notNullValue()));

        NoticeResponse notice = res.getNotice();
        assertThat(notice.getMessage(), is("message"));
    }

    @Test
    void itShouldParseClosedResponse() {
        Response res = JsonReader.fromJson("""
                [ "CLOSED", "subscription_id", "message" ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.CLOSED));
        assertThat(res.getClosed(), is(notNullValue()));

        ClosedResponse closed = res.getClosed();
        assertThat(closed.getSubscriptionId(), is("subscription_id"));
        assertThat(closed.getMessage(), is("message"));
    }

    @Test
    void itShouldParseEoseResponse() {
        Response res = JsonReader.fromJson("""
                [ "EOSE", "subscription_id" ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.EOSE));
        assertThat(res.getEose(), is(notNullValue()));

        EoseResponse eose = res.getEose();
        assertThat(eose.getSubscriptionId(), is("subscription_id"));
    }

    @Test
    void itShouldParseOkResponse() {
        Response res = JsonReader.fromJson("""
                [ "OK", "5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36", true, "" ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.OK));
        assertThat(res.getOk(), is(notNullValue()));

        OkResponse ok = res.getOk();
        assertThat(ok.getEventId(), is(ByteString.fromHex("5c83da77af1dec6d7289834998ad7aafbd9e2191396d75ec3cc27f5a77226f36")));
        assertThat(ok.getSuccess(), is(true));
        assertThat(ok.getMessage(), is(""));
    }

    @Test
    void itShouldParseCountResponse0() {
        Response res = JsonReader.fromJson("""
                [ "COUNT", "subscription_id", {
                  "count" : 21
                } ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.COUNT));
        assertThat(res.getCount(), is(notNullValue()));

        CountResponse count = res.getCount();
        assertThat(count.getSubscriptionId(), is("subscription_id"));
        assertThat(count.getResult().getCount(), is(21L));
        assertThat(count.getResult().getApproximate(), is(false));
    }

    @Test
    void itShouldParseCountResponse1() {
        Response res = JsonReader.fromJson("""
                [ "COUNT", "subscription_id", {
                  "count" : 42,
                  "approximate" : true
                } ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.COUNT));
        assertThat(res.getCount(), is(notNullValue()));

        CountResponse count = res.getCount();
        assertThat(count.getSubscriptionId(), is("subscription_id"));
        assertThat(count.getResult().getCount(), is(42L));
        assertThat(count.getResult().getApproximate(), is(true));
    }

    @Test
    void itShouldParseAuthResponse0() {
        Response res = JsonReader.fromJson("""
                [
                  "AUTH",
                  "challenge"
                ]
                """, Response.newBuilder());

        assertThat(res.getKindCase(), is(Response.KindCase.AUTH));
        assertThat(res.getAuth(), is(notNullValue()));

        AuthResponse auth = res.getAuth();
        assertThat(auth.getChallenge(), is("challenge"));
    }

    @Test
    void itShouldParseMetadata0() {
        ProfileMetadata metadata = JsonReader.fromJson("""
                {
                  "name": "name",
                  "about": "about",
                  "picture": "https://www.example.com/example.png"
                }
                """, ProfileMetadata.newBuilder());

        assertThat(metadata.getName(), is("name"));
        assertThat(metadata.getAbout(), is("about"));
        assertThat(metadata.getPicture(), is(URI.create("https://www.example.com/example.png").toString()));
        assertThat(metadata.getDisplayName(), is(""));
        assertThat(metadata.getWebsite(), is(""));
        assertThat(metadata.getBanner(), is(""));
        assertThat(metadata.getBot(), is(false));
        assertThat(metadata.getNip05(), is(""));
        assertThat(metadata.getLud16(), is(""));
    }

    @Test
    void itShouldParseMetadata1() {
        ProfileMetadata metadata = JsonReader.fromJson("""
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
                """, ProfileMetadata.newBuilder());

        assertThat(metadata.getName(), is("name"));
        assertThat(metadata.getAbout(), is("about"));
        assertThat(metadata.getPicture(), is(URI.create("https://www.example.com/picture.png").toString()));
        assertThat(metadata.getDisplayName(), is("display name"));
        assertThat(metadata.getWebsite(), is(URI.create("https://www.example.com/").toString()));
        assertThat(metadata.getBanner(), is(URI.create("https://www.example.com/banner.png").toString()));
        assertThat(metadata.getBot(), is(Boolean.TRUE));
        assertThat(metadata.getNip05(), is("nip05@example.com"));
        assertThat(metadata.getLud16(), is("lud16@example.com"));
    }

    @Test
    void itShouldParseMetadata2() {
        ProfileMetadata metadata0 = JsonReader.fromJson("{}", ProfileMetadata.newBuilder());

        assertThat(metadata0.getName(), is(""));
        assertThat(metadata0.getAbout(), is(""));
        assertThat(metadata0.getPicture(), is(""));
        assertThat(metadata0.getDisplayName(), is(""));
        assertThat(metadata0.getWebsite(), is(""));
        assertThat(metadata0.getBanner(), is(""));
        assertThat(metadata0.getBot(), is(false));
        assertThat(metadata0.getNip05(), is(""));
        assertThat(metadata0.getLud16(), is(""));

        ProfileMetadata metadata1 = JsonReader.fromJson("""
                {
                  "name": "name"
                }
                """, ProfileMetadata.newBuilder());

        assertThat(metadata1.getName(), is("name"));
        assertThat(metadata1.getAbout(), is(""));
        assertThat(metadata1.getPicture(), is(""));

        ProfileMetadata metadata2 = JsonReader.fromJson("""
                {
                  "about": "about"
                }
                """, ProfileMetadata.newBuilder());

        assertThat(metadata2.getName(), is(""));
        assertThat(metadata2.getAbout(), is("about"));
        assertThat(metadata2.getPicture(), is(""));


        ProfileMetadata metadata3 = JsonReader.fromJson("""
                {
                  "picture": "https://www.example.com/example.png"
                }
                """, ProfileMetadata.newBuilder());

        assertThat(metadata3.getName(), is(""));
        assertThat(metadata3.getAbout(), is(""));
        assertThat(metadata3.getPicture(), is(URI.create("https://www.example.com/example.png").toString()));
    }

    @Test
    void itShouldParseMetadata3() {
        String json = """
                {
                  "id":"5bbb27cf3c5079cea00b1a4f5943f5790d7ed855fc4f3700514d58976574240b",
                  "pubkey":"6e468422dfb74a5738702a8823b9b28168abab8655faacb6853cd0ee15deee93",
                  "created_at":1714851835,
                  "kind":0,
                  "tags":[["alt","User profile for Gigi"]],
                  "content":"{\\"name\\":\\"Gigi\\",\\"nip05\\":\\"_@dergigi.com\\",\\"about\\":\\"not doing DMs â¢ not writing 21waysbook.com â¢ helping opensats.org â¢ painting twentyone.world â¢ maintaining bitcoin-resources.com & nostr-resources.com â¢ starting toomanyprojects.xyz ð¥\\",\\"lud16\\":\\"dergigi@primal.net\\",\\"display_name\\":\\"Gigi\\",\\"picture\\":\\"https://dergigi.com/assets/images/avatars/07.png\\",\\"banner\\":\\"https://cdn.nostr.build/i/0aeb7560c271bbb1cef00760989acd9dd3f37bdc42b37852eecb0d0b70a3e862.jpg\\",\\"website\\":\\"https://dergigi.com\\"}",
                  "sig":"a773117b6d866198474655559c44af86cedc230faac589e45399551151ad1125a94701c3008f32444ce332db647eddfd71a2c963f9ad88597cac98ebeaee304b"
                }
                """;

        Event event = JsonReader.fromJson(json, Event.newBuilder());

        ProfileMetadata metadata = JsonReader.fromJson(event.getContent(), ProfileMetadata.newBuilder());
        assertThat(metadata.getName(), is("Gigi"));
        assertThat(metadata.getAbout(), is(startsWith("not")));
        assertThat(metadata.getPicture(), is(URI.create("https://dergigi.com/assets/images/avatars/07.png").toString()));
        assertThat(metadata.getDisplayName(), is("Gigi"));
        assertThat(metadata.getWebsite(), is(URI.create("https://dergigi.com").toString()));
        assertThat(metadata.getBanner(), is(URI.create("https://cdn.nostr.build/i/0aeb7560c271bbb1cef00760989acd9dd3f37bdc42b37852eecb0d0b70a3e862.jpg").toString()));
        assertThat(metadata.getBot(), is(false));
        assertThat(metadata.getNip05(), is("_@dergigi.com"));
        assertThat(metadata.getLud16(), is("dergigi@primal.net"));
    }

    @Test
    void itShouldFailToParseMalformedJson() {
        assertThrows(InvalidMessageException.class, () -> JsonResponseReader.fromJson("", Response.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonResponseReader.fromJson("not json", Response.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonResponseReader.fromJson("{", Response.newBuilder()));
    }

    @Test
    void itShouldFailToParseResponseWithInvalidCommand() {
        assertThrows(InvalidMessageException.class, () -> JsonResponseReader.fromJson("[1]", Response.newBuilder()));
    }

    @Test
    void itShouldFailToParseResponseWithDuplicateKeys() {
        assertThrows(InvalidMessageException.class, () -> JsonResponseReader.fromJson("""
                [
                  "EVENT",
                  "subscription_id",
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
                """, Response.newBuilder()));
        assertThrows(InvalidMessageException.class, () -> JsonResponseReader.fromJson("""
                ["COUNT", "subscription_id", {"count": 1, "count": 2}]
                """, Response.newBuilder()));
    }

    @Test
    void itShouldFailToParseResponsesWithMissingArguments() {
        assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("[\"EVENT\", \"subscription_id\"]", Response.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("[\"OK\", \"event_id\", true]", Response.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("[\"EOSE\"]", Response.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("[\"CLOSED\", \"subscription_id\"]", Response.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("[\"NOTICE\"]", Response.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("[\"COUNT\", \"subscription_id\"]", Response.newBuilder()));
        assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("[\"AUTH\"]", Response.newBuilder()));
    }

    @Test
    void itShouldFailToParseOkResponseWithInvalidEventId() {
        assertThrows(InvalidMessageException.class, () -> JsonResponseReader.fromJson("""
                ["OK", "not-hex", true, ""]
                """, Response.newBuilder()));
    }

    @Test
    void itShouldFailToParseCountResponseWithMissingCount() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("""
                ["COUNT", "subscription_id", {}]
                """, Response.newBuilder()));

        assertThat(exception.getMessage(), is("Missing property 'count'"));
    }

    @Test
    void itShouldFailToParseCountResponseWithInvalidResult() {
        assertThrows(InvalidMessageException.class, () -> JsonResponseReader.fromJson("""
                ["COUNT", "subscription_id", {"count": "not-a-number"}]
                """, Response.newBuilder()));
    }

    @Test
    void itShouldRejectTrailingContent() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("""
                ["NOTICE", "hello"] trailing
                """, Response.newBuilder()));

        assertThat(exception.getMessage(), is("Unexpected trailing content"));
    }

    @Test
    void itShouldAllowTrailingWhitespace() {
        Response response = JsonResponseReader.fromJson("[ \"NOTICE\", \"hello\" ] \t\r\n", Response.newBuilder());

        assertThat(response.getNotice().getMessage(), is("hello"));
    }

    @Test
    void itShouldAllowTrailingWhitespaceWhenParsingEvent() {
        Event event = JsonReader.fromJson("""
                {
                  "id": "",
                  "pubkey": "",
                  "created_at": 0,
                  "kind": 0,
                  "tags": [ ],
                  "content": "GM",
                  "sig": ""
                }
                """ + "\t\r\n", Event.newBuilder());

        assertThat(event.getContent(), is("GM"));
    }

    @Test
    void itShouldRejectTrailingContentWhenParsingEvent() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJson("""
                {
                  "id": "",
                  "pubkey": "",
                  "created_at": 0,
                  "kind": 0,
                  "tags": [ ],
                  "content": "",
                  "sig": ""
                } trailing
                """, Event.newBuilder()));

        assertThat(exception.getMessage(), is("Unexpected trailing content"));
    }

    @Test
    void itShouldParseContentWithQuotesAndBrackets() {
        String content = "a \" ] b";
        Event event = Event.newBuilder()
                .setContent(content)
                .build();

        Event parsed = JsonReader.fromJson(JsonWriter.toJson(event), Event.newBuilder());

        assertThat(parsed.getContent(), is(content));
    }

    @Test
    void itShouldFailToParseNonObjectEvent() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("""
                ["EVENT", "subscription_id", "not-an-object"]
                """, Response.newBuilder()));

        assertThat(exception.getMessage(), is("Expected event to be a JSON object"));
    }

    @Test
    void itShouldFailToParseNonObjectCountResult() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> JsonResponseReader.fromJson("""
                ["COUNT", "subscription_id", "not-an-object"]
                """, Response.newBuilder()));

        assertThat(exception.getMessage(), is("Expected count result to be a JSON object"));
    }

    @Test
    void itShouldFailToParseEmptyResponse() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson("[]", Response.newBuilder()));

        assertThat(e.getMessage(), is("Missing message type"));
    }

    @Test
    void itShouldParseResponseWithKindNotSetCommandAsUnknown() {
        Response message = JsonReader.fromJson("[\"KIND_NOT_SET\"]", Response.newBuilder());

        assertThat(message.getKindCase(), is(Response.KindCase.UNKNOWN));
        assertThat(message.getUnknown().getType(), is("KIND_NOT_SET"));
    }

    @Test
    void itShouldFailToParseOkResponseWithNonBooleanSuccess() {
        // NIP-01: ["OK", <event_id>, <true|false>, <message>]
        for (String success : new String[]{"\"true\"", "\"yes\"", "1", "null"}) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJson("""
                    ["OK", "b1a649ebe8b435ec71d3784793f3bbf4b93e64e17568a741aecd4c7ddeafce30", %s, ""]
                    """.formatted(success), Response.newBuilder()), success);

            assertThat(e.getMessage(), is("Expected OK success to be a boolean"));
        }
    }

    @Test
    void itShouldParseOkResponseWithParams() {
        Response res = JsonReader.fromJson("""
                ["OK", "b1a649ebe8b435ec71d3784793f3bbf4b93e64e17568a741aecd4c7ddeafce30", false, "rate-limited: slow down there chief", "1000"]
                """, Response.newBuilder());

        assertThat(res.getOk().getMessage(), is("rate-limited: slow down there chief"));
        assertThat(res.getOk().getParams(), is("1000"));
    }

    @Test
    void itShouldParseClosedResponseWithParams() {
        Response res = JsonReader.fromJson("""
                ["CLOSED", "sub1", "rate-limited: slow down there chief", "2500"]
                """, Response.newBuilder());

        assertThat(res.getClosed().getMessage(), is("rate-limited: slow down there chief"));
        assertThat(res.getClosed().getParams(), is("2500"));
    }

    @Test
    void itShouldParseParamsLeniently() {
        Response numeric = JsonReader.fromJson("""
                ["CLOSED", "sub1", "rate-limited: slow down there chief", 2500]
                """, Response.newBuilder());
        Response nullParams = JsonReader.fromJson("""
                ["OK", "b1a649ebe8b435ec71d3784793f3bbf4b93e64e17568a741aecd4c7ddeafce30", true, "", null]
                """, Response.newBuilder());

        assertThat(numeric.getClosed().getParams(), is("2500"));
        assertThat(nullParams.getOk().getParams(), is(""));

    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"1000\"         | 1000",
            "1000             | 1000",
            "1000.0           | 1000",
            "1e3              | 1000",
            "1.5              | 1.5",
            "-1               | -1",
            "true             | true",
            "{\"a\":[1,2.5]}  | {\"a\":[1,2.5]}",
            "[\"x\",1]        | [\"x\",1]",
            "1e2147483647     | 1E+2147483647"})
    void itShouldKeepNonStringParamsAsJsonText(String params, String expected) {
        Response ok = JsonReader.fromJson("""
                ["OK", "b1a649ebe8b435ec71d3784793f3bbf4b93e64e17568a741aecd4c7ddeafce30", false, "rate-limited: slow down", %s]
                """.formatted(params), Response.newBuilder());
        Response closed = JsonReader.fromJson("""
                ["CLOSED", "sub1", "rate-limited: slow down", %s]
                """.formatted(params), Response.newBuilder());

        assertThat(ok.getOk().getParams(), is(expected));
        assertThat(closed.getClosed().getParams(), is(expected));
    }

    @Test
    void itShouldParseCountResponseWithHll() {
        // NIP-45: ["COUNT", <subscription_id>, {"count": <integer>, "hll": "<hex>"}]
        Response res = JsonReader.fromJson("""
                ["COUNT", "sub1", {"count": 16578, "hll": "%s"}]
                """.formatted(HLL), Response.newBuilder());

        assertThat(res.getCount().getResult().getCount(), is(16578L));
        assertThat(res.getCount().getResult().getHll(), is(ByteString.fromHex(HLL)));
        assertThat(res.getCount().getResult().getHll().size(), is(256));
    }

    @Test
    void itShouldFailToParseCountResponseWithInvalidHll() {
        assertThrows(IllegalArgumentException.class, () -> JsonReader.fromJson("""
                ["COUNT", "sub1", {"count": 1, "hll": "not-hex"}]
                """, Response.newBuilder()));
    }

    // 256 registers of one byte each, i.e. 512 hex characters (NIP-45)
    private static final String HLL = "030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c030a01080f060d040b020900070e050c";
}
