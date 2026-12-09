package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbk.nostr.proto.*;
import org.tbk.nostr.util.MoreEvents;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Examples from the NIPs at commit
 * <a href="https://github.com/nostr-protocol/nips/tree/7b2b4633a305db26e8356bb5454a6c190ad6083e">7b2b463</a>,
 * copied verbatim, so that reading, writing and the serialization for signing are checked against
 * messages produced by other implementations.
 *
 * <p>The events are the examples of the NIPs whose id matches their content (others were edited
 * by hand); they are stored in {@code src/test/resources/nips}, named after their NIP and kind.
 */
class NipExamplesTest {

    private static final HexFormat HEX = HexFormat.of();

    private static String resource(String name) {
        try (InputStream in = NipExamplesTest.class.getResourceAsStream("/nips/" + name)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource: " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256Hex(String value) {
        try {
            return HEX.formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // --- events

    @ParameterizedTest
    @ValueSource(strings = {
            "nip13-kind1.json", // proof of work
            "nip17-kind1059-1.json", // gift wrap
            "nip17-kind1059-2.json",
            "nip48-kind1.json", // proxy tags, properties in a different order
            "nip53-kind1311.json", // live chat message
            "nip59-kind13.json", // seal
    })
    void itShouldComputeTheIdOfEventsOfOtherImplementations(String name) {
        Event event = JsonReader.fromJson(resource(name), Event.newBuilder());

        // hashed here instead of with nostr-core, which uses the serialization under test
        assertThat(sha256Hex(JsonWriter.toJsonForSigning(event)), is(HEX.formatHex(event.getId().toByteArray())));
        assertThat(MoreEvents.hasValidSignature(event), is(true));
        assertThat(Nip01Validator.validate(event), is(List.of()));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "nip13-kind1.json",
            "nip17-kind1059-1.json",
            "nip17-kind1059-2.json",
            "nip48-kind1.json",
            "nip53-kind1311.json",
            "nip59-kind13.json",
    })
    void itShouldWriteEventsOfOtherImplementationsAsTheSameJsonValue(String name) {
        String json = resource(name);

        String written = JsonWriter.toJson(JsonReader.fromJson(json, Event.newBuilder()));

        assertThat(Json.json.anyFrom(written), is(Json.json.anyFrom(json)));
    }

    @Test
    void itShouldReadTheEventOfNip13() {
        Event event = JsonReader.fromJson(resource("nip13-kind1.json"), Event.newBuilder());

        assertThat(HEX.formatHex(event.getId().toByteArray()), is("000006d8c378af1779d2feebc7603a125d99eca0ccf1085959b307f64e5dd358"));
        assertThat(event.getCreatedAt(), is(1651794653L));
        assertThat(event.getKind(), is(1));
        assertThat(event.getTagsList(), is(List.of(TagValue.newBuilder()
                .setName("nonce").addValues("776797").addValues("20")
                .build())));
        assertThat(event.getContent(), is("It's just me mining my own business"));
    }

    // --- NIP-45: COUNT, with placeholders replaced (e.g. <query_id>)

    private static final String PUBKEY = "a48380f4cfcc1ad5378294fcac36439770f9c878dd880ffa94bb74ea54a6f243";

    private static final String HLL_16578 = "0607070505060806050508060707070706090d080b0605090607070b07090606060b0705070709050807080805080407060906080707080507070805060509040a0b06060704060405070706080607050907070b08060808080b080607090a06060805060604070908050607060805050d05060906090809080807050e0705070507060907060606070708080b0807070708080706060609080705060604060409070a0808050a0506050b0810060a0908070709080b0a07050806060508060607080606080707050806080c0a0707070a080808050608080f070506070706070a0908090c080708080806090508060606090906060d07050708080405070708";

    private static final String HLL_2044 = "01ef070505060806050508060707070706090d080b0605090607070b07090606060b0705070709050807080805080407060906080707080507070805060509040a0b06060704060405070706080607050907070b08060808080b080607090a06060805060604070908050607060805050d05060906090809080807050e0705070507060907060606070708080b0807070708080706060609080705060604060409070a0808050a0506050b0810060a0908070709080b0a07050806060508060607080606080707050806080c0a0707070a080808050608080f070506070706070a0908090c080708080806090508060606090906060d07050708080405070708";

    @Test
    void itShouldReadCountRequestsOfNip45() {
        Request notesAndReactions = JsonReader.fromJson("""
                ["COUNT", "q", {"kinds": [1, 7], "authors": ["%s"]}]""".formatted(PUBKEY), Request.newBuilder());
        Request followers = JsonReader.fromJson("""
                ["COUNT", "q", {"kinds": [3], "#p": ["%s"]}]""".formatted(PUBKEY), Request.newBuilder());

        assertThat(notesAndReactions.getCount().getId(), is("q"));
        assertThat(notesAndReactions.getCount().getFiltersList(), is(List.of(Filter.newBuilder()
                .setKinds(KindList.newBuilder().addValues(1).addValues(7))
                .setAuthors(IdList.newBuilder().addValues(ByteString.fromHex(PUBKEY)))
                .build())));
        assertThat(followers.getCount().getFilters(0).getTags(0), is(TagFilter.newBuilder()
                .setName("p").addValues(PUBKEY)
                .build()));
        assertThat(Nip01Validator.validate(notesAndReactions), is(List.of()));
        assertThat(Nip01Validator.validate(followers), is(List.of()));
    }

    @Test
    void itShouldReadCountResponsesOfNip45() {
        CountResult count = readCountResult("""
                ["COUNT", "q", {"count": 5}]""");
        CountResult approximate = readCountResult("""
                ["COUNT", "q", {"count": 93412452, "approximate": true}]""");

        assertThat(count, is(CountResult.newBuilder().setCount(5).build()));
        assertThat(approximate, is(CountResult.newBuilder().setCount(93412452).setApproximate(true).build()));
    }

    @Test
    void itShouldReadAndWriteHyperLogLogCountResponsesOfNip45() {
        for (Map.Entry<Long, String> example : Map.of(16578L, HLL_16578, 2044L, HLL_2044).entrySet()) {
            String json = """
                    ["COUNT", "q", {"count": %d, "hll": "%s"}]""".formatted(example.getKey(), example.getValue());

            Response response = JsonReader.fromJson(json, Response.newBuilder());

            assertThat(response.getCount().getResult().getCount(), is(example.getKey()));
            // NIP-45: 256 registers of one byte each
            assertThat(response.getCount().getResult().getHll().size(), is(256));
            assertThat(Nip01Validator.validate(response), is(List.of()));
            assertThat(JsonWriter.toJson(response), is("""
                    ["COUNT","q",{"count":%d,"approximate":false,"hll":"%s"}]""".formatted(example.getKey(), example.getValue())));
        }
    }

    @Test
    void itShouldReadClosedResponseOfNip45() {
        Response response = JsonReader.fromJson("""
                ["CLOSED", "q", "auth-required: cannot count other people's DMs"]""", Response.newBuilder());

        assertThat(response.getClosed(), is(ClosedResponse.newBuilder()
                .setSubscriptionId("q")
                .setMessage("auth-required: cannot count other people's DMs")
                .build()));
    }

    private static CountResult readCountResult(String json) {
        return JsonReader.fromJson(json, Response.newBuilder()).getCount().getResult();
    }
}
