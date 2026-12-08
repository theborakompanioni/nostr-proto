package org.tbk.nostr.proto.json;

import com.google.protobuf.Descriptors;
import org.tbk.nostr.proto.*;
import tools.jackson.jr.ob.JSONComposer;
import tools.jackson.jr.ob.comp.ArrayComposer;
import tools.jackson.jr.ob.comp.ObjectComposer;

import java.util.HexFormat;

import static org.tbk.nostr.proto.json.Json.json;

/**
 * Writes NIP-01 relay messages as JSON.
 */
final class JsonResponseWriter {

    private JsonResponseWriter() {
        throw new UnsupportedOperationException();
    }

    static String toJson(Response val) {
        return switch (val.getKindCase()) {
            case EVENT -> toJson(val.getEvent());
            case OK -> toJson(val.getOk());
            case EOSE -> toJson(val.getEose());
            case CLOSED -> toJson(val.getClosed());
            case NOTICE -> toJson(val.getNotice());
            case COUNT -> toJson(val.getCount());
            case AUTH -> toJson(val.getAuth());
            case KIND_NOT_SET -> throw new IllegalArgumentException("Kind not set");
        };
    }

    private static String toJson(EventResponse val) {
        return json
                .composeString()
                .startArray()
                .add("EVENT")
                .add(Json.checkSubscriptionId(val.getSubscriptionId()))
                .addPOJO(Json.eventAsMap(val.getEvent()))
                .end()
                .finish();
    }

    private static String toJson(OkResponse val) {
        ArrayComposer<JSONComposer<String>> array = json
                .composeString()
                .startArray()
                .add("OK")
                .add(HexFormat.of().formatHex(val.getEventId().toByteArray()))
                .add(val.getSuccess())
                .add(val.getMessage());
        if (!val.getParams().isEmpty()) {
            array.add(val.getParams());
        }
        return array.end().finish();
    }

    private static String toJson(EoseResponse val) {
        return Json.toJsonArray(json, "EOSE", Json.checkSubscriptionId(val.getSubscriptionId()));
    }

    private static String toJson(ClosedResponse val) {
        String subscriptionId = Json.checkSubscriptionId(val.getSubscriptionId());
        return val.getParams().isEmpty()
                ? Json.toJsonArray(json, "CLOSED", subscriptionId, val.getMessage())
                : Json.toJsonArray(json, "CLOSED", subscriptionId, val.getMessage(), val.getParams());
    }

    private static String toJson(NoticeResponse val) {
        return Json.toJsonArray(json, "NOTICE", val.getMessage());
    }

    private static String toJson(CountResponse val) {
        Descriptors.Descriptor descriptor = CountResult.getDescriptor();
        Descriptors.FieldDescriptor countField = descriptor.findFieldByNumber(CountResult.COUNT_FIELD_NUMBER);
        Descriptors.FieldDescriptor approximateField = descriptor.findFieldByNumber(CountResult.APPROXIMATE_FIELD_NUMBER);
        Descriptors.FieldDescriptor hllField = descriptor.findFieldByNumber(CountResult.HLL_FIELD_NUMBER);

        ObjectComposer<ArrayComposer<JSONComposer<String>>> result = json
                .composeString()
                .startArray()
                .add("COUNT")
                .add(Json.checkSubscriptionId(val.getSubscriptionId()))
                .startObject()
                .putObject(countField.getJsonName(), Json.unsignedNumber(val.getResult().getCount()))
                .put(approximateField.getJsonName(), val.getResult().getApproximate());
        if (!val.getResult().getHll().isEmpty()) {
            result.put(hllField.getJsonName(), HexFormat.of().formatHex(val.getResult().getHll().toByteArray()));
        }
        return result.end().end().finish();
    }

    private static String toJson(AuthResponse val) {
        return Json.toJsonArray(json, "AUTH", val.getChallenge());
    }
}
