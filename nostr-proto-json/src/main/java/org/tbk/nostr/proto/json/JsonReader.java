package org.tbk.nostr.proto.json;

import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.ProfileMetadata;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.Response;

/**
 * Reads NIP-01 messages from JSON.
 *
 * <pre>{@code
 * Request request = JsonReader.fromJson("""
 *         ["REQ", "subscription_id", {"kinds": [1], "limit": 10}]
 *         """, Request.newBuilder());
 * }</pre>
 *
 * <p>Malformed JSON throws an unchecked exception from the JSON parser; trailing content after the
 * JSON value throws an {@link IllegalArgumentException}.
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
     * {@code AUTH}.
     *
     * @param val     the JSON message
     * @param request the builder to populate
     * @return the parsed request
     * @throws IllegalArgumentException if the message is not a valid client message
     */
    public static Request fromJson(String val, Request.Builder request) {
        return JsonRequestReader.fromJson(val, request);
    }

    /**
     * Reads a relay message.
     *
     * <p>Supported messages are {@code EVENT}, {@code OK}, {@code EOSE}, {@code CLOSED},
     * {@code NOTICE}, {@code COUNT} and {@code AUTH}.
     *
     * @param val      the JSON message
     * @param response the builder to populate
     * @return the parsed response
     * @throws IllegalArgumentException if the message is not a valid relay message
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
     * @throws IllegalArgumentException if a required property is missing or has an invalid value
     */
    public static Event fromJson(String val, Event.Builder event) {
        return Json.eventFromMap(Json.mapFrom(val), event);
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
     * @throws IllegalArgumentException if a property has an invalid value
     */
    public static Event.Builder fromJsonPartial(String val, Event.Builder event) {
        return Json.eventFromMapPartial(Json.mapFrom(val), event);
    }
}
