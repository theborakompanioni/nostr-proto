package org.tbk.nostr.proto.json;

import com.google.protobuf.Descriptors.FieldDescriptor;
import org.tbk.nostr.proto.*;
import tools.jackson.jr.ob.JSONComposer;
import tools.jackson.jr.ob.comp.ArrayComposer;
import tools.jackson.jr.ob.comp.ObjectComposer;

import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.tbk.nostr.proto.json.Json.json;

/**
 * Writes NIP-01 client messages as JSON.
 */
final class JsonRequestWriter {

    private JsonRequestWriter() {
        throw new UnsupportedOperationException();
    }

    static String toJson(Request val) {
        return switch (val.getKindCase()) {
            case EVENT -> toJson(val.getEvent());
            case REQ -> toJson(val.getReq());
            case CLOSE -> toJson(val.getClose());
            case COUNT -> toJson(val.getCount());
            case AUTH -> toJson(val.getAuth());
            case UNKNOWN -> Json.toJson(val.getUnknown());
            case KIND_NOT_SET -> throw new IllegalArgumentException("Kind not set");
        };
    }

    static String toJson(ProfileMetadata val) {
        ObjectComposer<JSONComposer<String>> builder = json
                .composeString()
                .startObject();

        Map<FieldDescriptor, Object> allFields = val.getAllFields();
        for (Map.Entry<FieldDescriptor, Object> entry : allFields.entrySet()) {
            if (entry.getValue() instanceof Birthday birthday) {
                ObjectComposer<ObjectComposer<JSONComposer<String>>> birthdayObject =
                        builder.startObjectProperty(entry.getKey().getJsonName());
                // the parts are uint32, written unsigned like the other unsigned numbers
                birthday.getAllFields().forEach((field, value) ->
                        birthdayObject.put(field.getJsonName(), Integer.toUnsignedLong((Integer) value)));
                birthdayObject.end();
            } else {
                builder.putObject(entry.getKey().getJsonName(), entry.getValue());
            }
        }
        return builder.end().finish();
    }

    private static String toJson(CloseRequest val) {
        return json
                .composeString()
                .startArray()
                .add("CLOSE")
                .add(val.getId())
                .end()
                .finish();
    }

    private static String toJson(EventRequest val) {
        return toJsonWithEvent("EVENT", val.getEvent());
    }

    private static String toJson(AuthRequest val) {
        return toJsonWithEvent("AUTH", val.getEvent());
    }

    private static String toJson(ReqRequest val) {
        return toJsonWithSubscriptionIdAndFilter("REQ", val.getId(), val.getFiltersList());
    }

    private static String toJson(CountRequest val) {
        return toJsonWithSubscriptionIdAndFilter("COUNT", val.getId(), val.getFiltersList());
    }

    /**
     * Writes an event as JSON.
     */
    // @VisibleForTesting
    static String toJson(Event event) {
        return json.asString(Json.eventAsMap(event));
    }

    // @VisibleForTesting
    static String toJson(Filter filter) {
        return json.asString(Json.filterAsMap(filter));
    }

    /**
     * Writes an event for signing; see {@link JsonWriter#toJsonForSigning(EventOrBuilder)}.
     */
    static String toJsonForSigning(EventOrBuilder e) {
        // Written by hand: the event id depends on the exact bytes, so escaping must match other
        // implementations (e.g. JSON.stringify), which the JSON library does not guarantee.
        StringBuilder sb = new StringBuilder(128 + e.getContent().length());
        sb.append("[0,");
        appendJsonString(sb, HexFormat.of().formatHex(e.getPubkey().toByteArray()));
        sb.append(',').append(Long.toUnsignedString(e.getCreatedAt()));
        sb.append(',').append(Integer.toUnsignedString(e.getKind()));
        sb.append(",[");
        for (int i = 0; i < e.getTagsCount(); i++) {
            TagValue tag = e.getTags(i);
            sb.append(i == 0 ? "[" : ",[");
            appendJsonString(sb, tag.getName());
            for (String value : tag.getValuesList()) {
                sb.append(',');
                appendJsonString(sb, value);
            }
            sb.append(']');
        }
        sb.append("],");
        appendJsonString(sb, e.getContent());
        return sb.append(']').toString();
    }

    /**
     * Appends a JSON string as required by NIP-01 for event serialization: {@code "}, {@code \},
     * {@code \n}, {@code \r}, {@code \t}, {@code \b} and {@code \f} use their short escapes, other
     * control characters and lone surrogates use lowercase hex escapes (e.g. backslash-{@code u001f}),
     * like {@code JSON.stringify}, and all other characters are verbatim.
     */
    private static void appendJsonString(StringBuilder sb, String value) {
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append("\\u00").append(Character.forDigit(c >> 4, 16)).append(Character.forDigit(c & 0xF, 16));
                    } else if (Character.isHighSurrogate(c) && i + 1 < value.length()
                            && Character.isLowSurrogate(value.charAt(i + 1))) {
                        // a valid surrogate pair is a single character, appended verbatim
                        sb.append(c).append(value.charAt(++i));
                    } else if (Character.isSurrogate(c)) {
                        // a lone surrogate cannot be encoded in UTF-8, escape it like JSON.stringify
                        sb.append("\\u").append(HexFormat.of().toHexDigits(c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    private static String toJsonWithEvent(String cmd, Event event) {
        return json
                .composeString()
                .startArray()
                .add(cmd)
                .addPOJO(Json.eventAsMap(event))
                .end()
                .finish();
    }

    private static String toJsonWithSubscriptionIdAndFilter(String cmd, String subscriptionId, List<Filter> filters) {
        ArrayComposer<JSONComposer<String>> arrayComposer = json
                .composeString()
                .startArray()
                .add(cmd)
                .add(subscriptionId);

        for (Filter it : filters) {
            arrayComposer.addPOJO(Json.filterAsMap(it));
        }
        return arrayComposer.end().finish();
    }
}
