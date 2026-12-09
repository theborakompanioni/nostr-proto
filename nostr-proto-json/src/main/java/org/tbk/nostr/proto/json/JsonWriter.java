package org.tbk.nostr.proto.json;

import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.EventOrBuilder;
import org.tbk.nostr.proto.ProfileMetadata;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.Response;

import static org.tbk.nostr.proto.json.Json.json;

/**
 * Writes NIP-01 messages as JSON.
 *
 * <p>Output is compact and deterministic; event properties follow NIP-01 order. Lone surrogates
 * (which cannot be encoded in UTF-8) are escaped (e.g. {@code \ud800}), so that the content and
 * thus the id of events survive sending, also in the JSON of an
 * {@link org.tbk.nostr.proto.UnknownMessage}.
 *
 * <p>Writing is permissive: anything the model can hold is written as-is, including messages that
 * violate NIP-01 (e.g. an empty subscription id or a {@code REQ} without filters), which is useful
 * for testing relays. Use {@link Nip01Validator} to check messages before sending them.
 *
 * <pre>{@code
 * String json = JsonWriter.toJson(Response.newBuilder()
 *         .setNotice(NoticeResponse.newBuilder().setMessage("hello"))
 *         .build());
 * // ["NOTICE","hello"]
 * }</pre>
 *
 * @see JsonReader
 * @see <a href="https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/01.md">NIP-01</a>
 */
public final class JsonWriter {

    private JsonWriter() {
        throw new UnsupportedOperationException();
    }

    /**
     * Writes a relay message.
     *
     * <p>Supported messages are {@code EVENT}, {@code OK}, {@code EOSE}, {@code CLOSED},
     * {@code NOTICE}, {@code COUNT} and {@code AUTH}. An {@link org.tbk.nostr.proto.UnknownMessage}
     * is written as its JSON, unchanged, or as {@code [<type>]} if no JSON is set.
     * The JSON is not checked: an {@code UnknownMessage} built by hand must hold valid JSON, so
     * build it with a JSON library instead of concatenating strings.
     *
     * @param val the message to write
     * @return the JSON message
     * @throws IllegalArgumentException if no message kind is set
     */
    public static String toJson(Response val) {
        return Json.escapeLoneSurrogates(JsonResponseWriter.toJson(val));
    }

    /**
     * Writes a client message.
     *
     * <p>Supported messages are {@code EVENT}, {@code REQ}, {@code CLOSE}, {@code COUNT} and
     * {@code AUTH}. An {@link org.tbk.nostr.proto.UnknownMessage} is written as its JSON,
     * unchanged, or as {@code [<type>]} if no JSON is set.
     * The JSON is not checked: an {@code UnknownMessage} built by hand must hold valid JSON, so
     * build it with a JSON library instead of concatenating strings.
     *
     * @param val the message to write
     * @return the JSON message
     * @throws IllegalArgumentException if no message kind is set
     */
    public static String toJson(Request val) {
        return Json.escapeLoneSurrogates(JsonRequestWriter.toJson(val));
    }

    /**
     * Writes profile metadata.
     *
     * <p>Unset properties (empty strings and {@code false}) are omitted.
     *
     * @param val the metadata to write
     * @return the JSON object
     */
    public static String toJson(ProfileMetadata val) {
        return Json.escapeLoneSurrogates(JsonRequestWriter.toJson(val));
    }

    /**
     * Writes a complete event.
     *
     * @param val the event to write
     * @return the JSON event
     */
    public static String toJson(Event val) {
        return Json.escapeLoneSurrogates(json
                .composeString()
                .addPOJO(Json.eventAsMap(val))
                .finish());
    }

    /**
     * Writes an event in the canonical form used for signing.
     *
     * <p>The result is the array {@code [0, pubkey, created_at, kind, tags, content]}. Its SHA-256
     * hash is the event id, which is what gets signed.
     *
     * <pre>{@code
     * Event event = Event.newBuilder()
     *         .setPubkey(pubkey)
     *         .setCreatedAt(1714851835)
     *         .setKind(1)
     *         .setContent("GM")
     *         .build();
     *
     * String json = JsonWriter.toJsonForSigning(event);
     * // [0,"<pubkey>",1714851835,1,[],"GM"]
     * }</pre>
     *
     * @param event the event to write
     * @return the serialized event
     * @see <a href="https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/01.md">NIP-01</a>
     */
    public static String toJsonForSigning(EventOrBuilder event) {
        return JsonRequestWriter.toJsonForSigning(event);
    }
}
