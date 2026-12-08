package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.tbk.nostr.identity.Signer;
import org.tbk.nostr.identity.SimpleSigner;
import org.tbk.nostr.proto.*;
import org.tbk.nostr.util.MoreEvents;
import tools.jackson.jr.ob.JSON;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonResponseWriterTest {
    private static final Signer testSigner = SimpleSigner.fromPrivateKeyHex("958c7ed568943914f3763e1034883710d8d33eb2ad20b41b0db7babff50a238e");

    @Test
    void itShouldWriteNoticeResponse0() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setNotice(NoticeResponse.newBuilder()
                        .setMessage("test")
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "NOTICE",
                  "test"
                ]
                """)));
    }

    @Test
    void itShouldWriteNoticeResponse1() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setNotice(NoticeResponse.newBuilder().build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "NOTICE",
                  ""
                ]
                """)));
    }

    @Test
    void itShouldWriteClosedResponse0() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setClosed(ClosedResponse.newBuilder()
                        .setSubscriptionId("subscription_id")
                        .setMessage("test")
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "CLOSED",
                  "subscription_id",
                  "test"
                ]
                """)));
    }

    @Test
    void itShouldWriteClosedResponse1() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setClosed(ClosedResponse.newBuilder()
                        .setSubscriptionId("subscription_id")
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "CLOSED",
                  "subscription_id",
                  ""
                ]
                """)));
    }

    @Test
    void itShouldWriteEventResponse() {
        Event.Builder partialEvent = MoreEvents.withEventId(Event.newBuilder()
                .setCreatedAt(1)
                .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                .setKind(1)
                .setContent("GM"));

        String json = JsonWriter.toJson(Response.newBuilder()
                .setEvent(EventResponse.newBuilder()
                        .setSubscriptionId("subscription_id")
                        .setEvent(partialEvent.build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "EVENT",
                  "subscription_id",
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
    void itShouldWriteCountResponse0() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setCount(CountResponse.newBuilder()
                        .setSubscriptionId("subscription_id")
                        .setResult(CountResult.newBuilder()
                                .setCount(21)
                                .setApproximate(true)
                                .build())
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "COUNT",
                  "subscription_id",
                  {
                    "count": 21,
                    "approximate": true
                  }
                ]
                """)));
    }

    @Test
    void itShouldWriteEoseResponse0() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setEose(EoseResponse.newBuilder()
                        .setSubscriptionId("subscription_id")
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "EOSE",
                  "subscription_id"
                ]
                """)));
    }

    @Test
    void itShouldWriteOkResponse0() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setOk(OkResponse.newBuilder()
                        .setEventId(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"))
                        .setSuccess(true)
                        .setMessage("test")
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "OK",
                  "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  true,
                  "test"
                ]
                """)));
    }

    @Test
    void itShouldWriteOkResponse1() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setOk(OkResponse.newBuilder()
                        .setEventId(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"))
                        .setSuccess(true)
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "OK",
                  "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  true,
                  ""
                ]
                """)));
    }

    @Test
    void itShouldWriteAuthResponse0() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setAuth(AuthResponse.newBuilder()
                        .setChallenge("challenge")
                        .build())
                .build());

        assertThat(JSON.std.anyFrom(json), is(JSON.std.anyFrom("""
                [
                  "AUTH",
                  "challenge"
                ]
                """)));
    }

    @Test
    void itShouldFailToWriteResponseWithoutKind() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonWriter.toJson(Response.newBuilder().build()));

        assertThat(e.getMessage(), is("Kind not set"));
    }

    @Test
    void itShouldWriteOkResponseWithParams() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setOk(OkResponse.newBuilder()
                        .setEventId(ByteString.fromHex("b1a649ebe8b435ec71d3784793f3bbf4b93e64e17568a741aecd4c7ddeafce30"))
                        .setSuccess(false)
                        .setMessage("rate-limited: slow down there chief")
                        .setParams("1000"))
                .build());

        assertThat(json, is("[\"OK\",\"b1a649ebe8b435ec71d3784793f3bbf4b93e64e17568a741aecd4c7ddeafce30\",false,\"rate-limited: slow down there chief\",\"1000\"]"));
    }

    @Test
    void itShouldWriteClosedResponseWithParams() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setClosed(ClosedResponse.newBuilder()
                        .setSubscriptionId("sub1")
                        .setMessage("rate-limited: slow down there chief")
                        .setParams("2500"))
                .build());

        assertThat(json, is("[\"CLOSED\",\"sub1\",\"rate-limited: slow down there chief\",\"2500\"]"));
    }

    @Test
    void itShouldWriteCountResponseWithHll() {
        String json = JsonWriter.toJson(Response.newBuilder()
                .setCount(CountResponse.newBuilder()
                        .setSubscriptionId("sub1")
                        .setResult(CountResult.newBuilder()
                                .setCount(5)
                                .setHll(ByteString.fromHex("0a0b0c"))))
                .build());

        assertThat(json, is("[\"COUNT\",\"sub1\",{\"count\":5,\"approximate\":false,\"hll\":\"0a0b0c\"}]"));
    }
}
