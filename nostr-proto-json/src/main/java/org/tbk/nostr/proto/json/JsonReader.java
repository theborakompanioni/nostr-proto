package org.tbk.nostr.proto.json;

import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.ProfileMetadata;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.Response;

import java.util.Map;

/**
 * Reads NIP-01 messages from JSON.
 *
 * <pre>{@code
 * Request request = JsonReader.fromJson("""
 *         ["REQ", "subscription_id", {"kinds": [1], "limit": 10}]
 *         """, Request.newBuilder());
 * }</pre>
 *
 * <p>The reader checks the structure only: the JSON shape and value types must match the model,
 * and values are not converted (e.g. tag values must be strings, numbers must be JSON numbers).
 * The one exception is the optional {@code params} of {@code OK} and {@code CLOSED} messages: a
 * value that is not a string is converted with {@link String#valueOf(Object)} (e.g.
 * {@code {"a":1}} becomes {@code "{a=1}"}), so it is kept for compatibility, but not as JSON.
 * Constraints of NIP-01 beyond that, such as the length of ids and subscription ids, are not
 * checked, so messages can be read even if a relay or client would reject them. Use
 * {@link Nip01Validator} to check them.
 *
 * <ul>
 *   <li>hex values are decoded but their length is not checked ({@code "ab"} is one byte)</li>
 *   <li>{@code REQ} and {@code COUNT} messages without filters are accepted</li>
 *   <li>numbers may be integral floats, e.g. {@code 1.0} or {@code 1e3}, but not {@code 1.5}</li>
 * </ul>
 *
 * <p>Invalid input, including {@code null}, malformed JSON and trailing content after the JSON
 * value, throws an {@link InvalidMessageException} with a short message that is safe to send back
 * to a client.
 *
 * <p>The given builder is filled while reading. If reading fails, the builder may be left
 * partially filled, so discard it instead of reusing it.
 *
 * @see JsonWriter
 * @see <a href="https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/01.md">NIP-01</a>
 */
public final class JsonReader {

    private JsonReader() {
        throw new UnsupportedOperationException();
    }

    /**
     * Reads a client message.
     *
     * <p>Supported commands are {@code EVENT}, {@code REQ}, {@code CLOSE}, {@code COUNT} and
     * {@code AUTH}. Messages of other types (e.g. {@code NEG-OPEN} from NIP-77) are returned as
     * {@link org.tbk.nostr.proto.UnknownMessage}, so that consumers can support them.
     *
     * @param val     the JSON message
     * @param request the builder to populate
     * @return the parsed request
     * @throws InvalidMessageException if the message is not a structurally valid client message
     */
    public static Request fromJson(String val, Request.Builder request) {
        return JsonRequestReader.fromJson(val, request);
    }

    /**
     * Reads a relay message.
     *
     * <p>Supported messages are {@code EVENT}, {@code OK}, {@code EOSE}, {@code CLOSED},
     * {@code NOTICE}, {@code COUNT} and {@code AUTH}. Messages of other types (e.g.
     * {@code NEG-MSG} from NIP-77) are returned as {@link org.tbk.nostr.proto.UnknownMessage}.
     *
     * @param val      the JSON message
     * @param response the builder to populate
     * @return the parsed response
     * @throws InvalidMessageException if the message is not a structurally valid relay message
     */
    public static Response fromJson(String val, Response.Builder response) {
        return JsonResponseReader.fromJson(val, response);
    }

    /**
     * Reads profile metadata, the content of a kind {@code 0} event.
     *
     * <p>Metadata is read leniently: properties that are missing, {@code null} or of the wrong
     * type keep their value on the builder, and unknown properties are ignored.
     *
     * @param val      the JSON object
     * @param metadata the builder to populate
     * @return the parsed metadata
     * @throws InvalidMessageException if the value is not a JSON object
     */
    public static ProfileMetadata fromJson(String val, ProfileMetadata.Builder metadata) {
        return JsonResponseReader.fromJson(val, metadata);
    }

    /**
     * Reads a complete event.
     *
     * <p>All properties are required; use {@link #fromJsonPartial(String, Event.Builder)} otherwise.
     *
     * <p>The event is merged into the builder: properties are overwritten, but tags are appended
     * to existing ones. Pass a new builder to read the event as-is.
     *
     * @param val   the JSON event
     * @param event the builder to populate
     * @return the parsed event
     * @throws InvalidMessageException if a required property is missing or has an invalid value
     */
    public static Event fromJson(String val, Event.Builder event) {
        Map<String, Object> map = Json.asJsonObject(Json.parseFirstValue(val), "event");
        try {
            Json.assertNoTrailingContent(val);
            return Json.eventFromMap(map, event);
        } catch (InvalidMessageException e) {
            throw e.withContext(null, null, Json.eventIdOrNull(map));
        }
    }

    /**
     * Reads an event that may lack some properties.
     *
     * <p>Properties missing from the JSON keep their value on the builder. Missing or empty
     * {@code tags} keep the builder's tags; a non-empty array replaces them. Unknown properties are
     * ignored.
     *
     * @param val   the JSON event
     * @param event the builder to populate
     * @return the given builder
     * @throws InvalidMessageException if a property has an invalid value
     */
    public static Event.Builder fromJsonPartial(String val, Event.Builder event) {
        Map<String, Object> map = Json.asJsonObject(Json.parseFirstValue(val), "event");
        try {
            Json.assertNoTrailingContent(val);
            return Json.eventFromMapPartial(map, event);
        } catch (InvalidMessageException e) {
            throw e.withContext(null, null, Json.eventIdOrNull(map));
        }
    }
}
