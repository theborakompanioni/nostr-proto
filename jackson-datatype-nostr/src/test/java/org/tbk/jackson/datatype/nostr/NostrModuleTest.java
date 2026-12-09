package org.tbk.jackson.datatype.nostr;

import com.google.protobuf.ByteString;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.tbk.nostr.identity.Signer;
import org.tbk.nostr.identity.SimpleSigner;
import org.tbk.nostr.proto.*;
import org.tbk.nostr.util.MoreEvents;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.jr.ob.JSON;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NostrModuleTest {
    private static final Signer testSigner = SimpleSigner.fromPrivateKeyHex("958c7ed568943914f3763e1034883710d8d33eb2ad20b41b0db7babff50a238e");

    private static final ObjectMapper objectMapper = JsonMapper.builder()
            .addModule(new NostrModule())
            .build();

    @Test
    void itShouldRegisterModuleCorrectly() {
        Assertions.assertThatCollection(objectMapper.registeredModules().stream()
                        .map(it -> it.getClass().getName())
                        .toList())
                .contains("org.tbk.jackson.datatype.nostr.NostrModule");

        Assertions.assertThatCollection(objectMapper.registeredModules().stream()
                        .map(JacksonModule::getModuleName)
                        .toList())
                .contains("NostrModule");
    }

    @Test
    void itShouldSerializeNostrEvent() throws IOException {
        Event event = MoreEvents.withEventId(Event.newBuilder()
                        .setCreatedAt(1)
                        .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                        .setKind(1)
                        .setContent("GM"))
                .build();

        String json = objectMapper.writeValueAsString(event);

        assertThat(JSON.std.anyFrom(json)).isEqualTo(JSON.std.anyFrom("""
                {
                  "id": "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  "pubkey": "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                  "created_at": 1,
                  "kind": 1,
                  "tags": [],
                  "content": "GM",
                  "sig": ""
                }
                """));
    }

    @Test
    void itShouldDeserializeNostrEvent() {
        Event event = MoreEvents.withEventId(Event.newBuilder()
                        .setCreatedAt(1)
                        .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                        .setKind(1)
                        .setContent("GM"))
                .build();

        Event parsedEvent = objectMapper.readValue("""
                {
                  "id": "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  "pubkey": "493557ea5445d54298010d895d964e286c5d8fd704ac03823c6ddb0317643cef",
                  "created_at": 1,
                  "kind": 1,
                  "tags": [],
                  "content": "GM",
                  "sig": ""
                }
                """, Event.class);

        assertThat(parsedEvent).isEqualTo(event);
    }

    @Test
    void itShouldSerializeNostrRequest() {
        Request request = Request.newBuilder()
                .setEvent(EventRequest.newBuilder()
                        .setEvent(MoreEvents.withEventId(Event.newBuilder()
                                        .setCreatedAt(1)
                                        .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                                        .setKind(1)
                                        .setContent("GM"))
                                .build())
                        .build())
                .build();

        String json = objectMapper.writeValueAsString(request);

        assertThat(JSON.std.anyFrom(json)).isEqualTo(JSON.std.anyFrom("""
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
                """));
    }

    @Test
    void itShouldDeserializeNostrRequest() {
        Request request = Request.newBuilder()
                .setEvent(EventRequest.newBuilder()
                        .setEvent(MoreEvents.withEventId(Event.newBuilder()
                                        .setCreatedAt(1)
                                        .setPubkey(ByteString.fromHex(testSigner.getPublicKey().value.toHex()))
                                        .setKind(1)
                                        .setContent("GM"))
                                .build())
                        .build())
                .build();

        Request parsedRequest = objectMapper.readValue("""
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
                """, Request.class);

        assertThat(parsedRequest).isEqualTo(request);
    }

    @Test
    void itShouldSerializeNostrResponse() {
        Response response = Response.newBuilder()
                .setOk(OkResponse.newBuilder()
                        .setEventId(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"))
                        .setSuccess(true)
                        .setMessage("test")
                        .build())
                .build();

        String json = objectMapper.writeValueAsString(response);

        assertThat(JSON.std.anyFrom(json)).isEqualTo(JSON.std.anyFrom("""
                [
                  "OK",
                  "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  true,
                  "test"
                ]
                """));
    }

    @Test
    void itShouldDeserializeNostrResponse() {
        Response response = Response.newBuilder()
                .setOk(OkResponse.newBuilder()
                        .setEventId(ByteString.fromHex("40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e"))
                        .setSuccess(true)
                        .setMessage("test")
                        .build())
                .build();

        Response parsedResponse = objectMapper.readValue("""
                [
                  "OK",
                  "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e",
                  true,
                  "test"
                ]
                """, Response.class);

        assertThat(parsedResponse).isEqualTo(response);
    }

    @Test
    void itShouldSerializeNostrProfileMetadata() {
        ProfileMetadata profileMetadata = ProfileMetadata.newBuilder()
                .setName("name")
                .setDisplayName("displayName")
                .setBot(true)
                .build();

        String json = objectMapper.writeValueAsString(profileMetadata);

        assertThat(JSON.std.anyFrom(json)).isEqualTo(JSON.std.anyFrom("""
                {
                  "name": "name",
                  "display_name": "displayName",
                  "bot": true
                }
                """));
    }

    @Test
    void itShouldDeserializeNostrProfileMetadata() {
        ProfileMetadata profileMetadata = ProfileMetadata.newBuilder()
                .setName("name")
                .setDisplayName("displayName")
                .setBot(true)
                .build();

        ProfileMetadata parsedProfileMetadata = objectMapper.readValue("""
                {
                  "name": "name",
                  "display_name": "displayName",
                  "bot": true
                }
                """, ProfileMetadata.class);

        assertThat(parsedProfileMetadata).isEqualTo(profileMetadata);
    }

    @Test
    void itShouldRoundTripUnknownRequest() throws IOException {
        Request request = objectMapper.readValue("[\"NEG-OPEN\",\"sub\",{},\"6100\"]", Request.class);

        assertThat(request.getKindCase()).isEqualTo(Request.KindCase.UNKNOWN);
        assertThat(request.getUnknown().getType()).isEqualTo("NEG-OPEN");
        assertThat(JSON.std.anyFrom(request.getUnknown().getJson())).isEqualTo(JSON.std.anyFrom("[\"NEG-OPEN\",\"sub\",{},\"6100\"]"));
        assertThat(JSON.std.anyFrom(objectMapper.writeValueAsString(request))).isEqualTo(JSON.std.anyFrom(request.getUnknown().getJson()));
    }

    @Test
    void itShouldRoundTripUnknownResponse() throws IOException {
        Response response = objectMapper.readValue("[\"NEG-MSG\",\"sub\",\"6100\"]", Response.class);

        assertThat(response.getKindCase()).isEqualTo(Response.KindCase.UNKNOWN);
        assertThat(response.getUnknown().getType()).isEqualTo("NEG-MSG");
        assertThat(JSON.std.anyFrom(objectMapper.writeValueAsString(response))).isEqualTo(JSON.std.anyFrom("[\"NEG-MSG\",\"sub\",\"6100\"]"));
    }

    @Test
    void itShouldExposeInvalidMessageExceptionWhenDeserializing() {
        Throwable e = Assertions.catchThrowable(() -> objectMapper.readValue("[\"REQ\",\"sub\",{\"search\":5}]", Request.class));

        Throwable cause = e;
        while (cause != null && !(cause instanceof org.tbk.nostr.proto.json.InvalidMessageException)) {
            cause = cause.getCause();
        }
        assertThat(cause).isInstanceOf(org.tbk.nostr.proto.json.InvalidMessageException.class);
        org.tbk.nostr.proto.json.InvalidMessageException invalid = (org.tbk.nostr.proto.json.InvalidMessageException) cause;
        assertThat(invalid.getMessage()).isEqualTo("Expected property 'search' to be a string");
        assertThat(invalid.getSubscriptionId()).contains("sub");
    }

    private static org.tbk.nostr.proto.json.InvalidMessageException invalidMessageCause(Throwable e) {
        Throwable cause = e;
        while (cause != null && !(cause instanceof org.tbk.nostr.proto.json.InvalidMessageException)) {
            cause = cause.getCause();
        }
        assertThat(cause).isInstanceOf(org.tbk.nostr.proto.json.InvalidMessageException.class);
        return (org.tbk.nostr.proto.json.InvalidMessageException) cause;
    }

    @Test
    void itShouldRejectNonIntegralNumbersLikeJsonReader() {
        // a tree would round 10.0000000000000001 to the double 10.0
        Throwable e = Assertions.catchThrowable(() -> objectMapper.readValue(
                "[\"REQ\",\"sub\",{\"limit\":10.0000000000000001}]", Request.class));

        assertThat(invalidMessageCause(e).getMessage()).isEqualTo("Expected property 'limit' to be an unsigned 32-bit integer");
    }

    @Test
    void itShouldReadIntegralFloatsLikeJsonReader() throws IOException {
        Request request = objectMapper.readValue("[\"REQ\",\"sub\",{\"limit\":1e3,\"since\":1.0}]", Request.class);

        assertThat(request.getReq().getFilters(0).getLimit()).isEqualTo(1000);
        assertThat(request.getReq().getFilters(0).getSince()).isEqualTo(1);
    }

    @Test
    void itShouldRejectDuplicateKeysLikeJsonReader() {
        // a tree would keep the last value only
        String json = "[\"REQ\",\"sub\",{\"limit\":1,\"limit\":2}]";
        Throwable e = Assertions.catchThrowable(() -> objectMapper.readValue(json, Request.class));
        Throwable direct = Assertions.catchThrowable(() -> org.tbk.nostr.proto.json.JsonReader.fromJson(json, Request.newBuilder()));

        assertThat(direct).isInstanceOf(org.tbk.nostr.proto.json.InvalidMessageException.class);
        assertThat(invalidMessageCause(e).getMessage()).isEqualTo(direct.getMessage());
    }

    @Test
    void itShouldKeepNumbersOfUnknownMessagesAsSent() throws IOException {
        Request request = objectMapper.readValue("[\"NEG-OPEN\", \"sub\", 1.50, 10.0000000000000001, 1E3]", Request.class);

        // same tokens, whitespace is not kept
        assertThat(request.getUnknown().getJson()).isEqualTo("[\"NEG-OPEN\",\"sub\",1.50,10.0000000000000001,1E3]");
    }

    @Test
    void itShouldReadNonArrayValuesLikeJsonReader() {
        for (String json : new String[]{"{\"REQ\":1}", "\"REQ\"", "1"}) {
            Throwable e = Assertions.catchThrowable(() -> objectMapper.readValue(json, Request.class));

            assertThat(invalidMessageCause(e).getMessage()).isEqualTo("Expected message to be a JSON array");
        }
    }

    @Test
    void itShouldReadMessagesNestedInOtherValues() throws IOException {
        List<Request> requests = objectMapper.readValue("[[\"CLOSE\",\"a\"],[\"CLOSE\",\"b\"]]", new TypeReference<>() {
        });

        assertThat(requests.stream().map(it -> it.getClose().getId()).toList()).containsExactly("a", "b");
    }

    @Test
    void itShouldEscapeLoneSurrogatesWhenSerializing() throws IOException {
        Event event = Event.newBuilder().setContent("a" + (char) 0xd800 + "b").build();

        String json = objectMapper.writeValueAsString(event);

        assertThat(json).contains("\"content\":\"a\\ud800b\"");
        String sent = new String(json.getBytes(java.nio.charset.StandardCharsets.UTF_8), java.nio.charset.StandardCharsets.UTF_8);
        assertThat(objectMapper.readValue(sent, Event.class)).isEqualTo(event);
    }

    @Test
    void itShouldRejectDeeplyNestedInput() {
        // untrusted input must not exhaust the stack: the parser limits the nesting depth
        String json = "[\"NEG-OPEN\"," + "[".repeat(100_000);

        Throwable e = Assertions.catchThrowable(() -> objectMapper.readValue(json, Request.class));

        assertThat(e).isInstanceOf(tools.jackson.core.JacksonException.class);
    }
}
