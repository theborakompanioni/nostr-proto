package org.tbk.nostr.proto.json;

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
            case UNKNOWN -> Json.toJson(val.getUnknown());
            case KIND_NOT_SET -> throw new IllegalArgumentException("Kind not set");
        };
    }

    private static String toJson(EventResponse val) {
        return json
                .composeString()
                .startArray()
                .add("EVENT")
                .add(val.getSubscriptionId())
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
        return Json.toJsonArray("EOSE", val.getSubscriptionId());
    }

    private static String toJson(ClosedResponse val) {
        String subscriptionId = val.getSubscriptionId();
        return val.getParams().isEmpty()
                ? Json.toJsonArray("CLOSED", subscriptionId, val.getMessage())
                : Json.toJsonArray("CLOSED", subscriptionId, val.getMessage(), val.getParams());
    }

    private static String toJson(NoticeResponse val) {
        return Json.toJsonArray("NOTICE", val.getMessage());
    }

    private static String toJson(CountResponse val) {
        ObjectComposer<ArrayComposer<JSONComposer<String>>> result = json
                .composeString()
                .startArray()
                .add("COUNT")
                .add(val.getSubscriptionId())
                .startObject()
                .putObject(Json.countResultCountName, Json.unsignedNumber(val.getResult().getCount()))
                .put(Json.countResultApproximateName, val.getResult().getApproximate());
        if (!val.getResult().getHll().isEmpty()) {
            result.put(Json.countResultHllName, HexFormat.of().formatHex(val.getResult().getHll().toByteArray()));
        }
        return result.end().end().finish();
    }

    private static String toJson(AuthResponse val) {
        return Json.toJsonArray("AUTH", val.getChallenge());
    }
}
