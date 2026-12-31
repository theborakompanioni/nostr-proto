package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbk.nostr.proto.*;

import java.util.Locale;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The reader checks the structure only: shapes and value types must match the model without
 * conversion; NIP-01 constraints such as lengths are left to {@link Nip01Validator}.
 */
class JsonReaderStructureTest {

    private static final String EVENT_ID = "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e";

    private static String event(String id, String tags) {
        return """
                {"id":%s,"pubkey":"00","created_at":1,"kind":1,"tags":%s,"content":"","sig":"00"}""".formatted(id, tags);
    }

    private static InvalidMessageException readRequestFailing(String json) {
        return assertThrows(InvalidMessageException.class, () -> JsonReader.fromJson(json, Request.newBuilder()), json);
    }

    private static InvalidMessageException readResponseFailing(String json) {
        return assertThrows(InvalidMessageException.class, () -> JsonReader.fromJson(json, Response.newBuilder()), json);
    }

    // --- value types, no coercion

    @Test
    void itShouldFailToReadNonStringTagValueOfEvent() {
        InvalidMessageException e = readRequestFailing("[\"EVENT\",%s]".formatted(event("\"" + EVENT_ID + "\"", "[[\"e\",1,null]]")));

        assertThat(e.getMessage(), is("Expected 'tags[0][1]' to be a string"));
        assertThat(e.getType(), is(Optional.of("EVENT")));
        assertThat(e.getEventId(), is(Optional.of(EVENT_ID)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[1,null]", "[null]", "[\"a\",1]", "[true]", "[{}]"})
    void itShouldFailToReadNonStringTagFilterValues(String values) {
        InvalidMessageException e = readRequestFailing("[\"REQ\",\"sub\",{\"#e\":%s}]".formatted(values));

        assertThat(e.getMessage(), is("Expected tag filter values to be strings"));
        assertThat(e.getType(), is(Optional.of("REQ")));
        assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"5", "true", "[]", "{}"})
    void itShouldFailToReadNonStringSearch(String search) {
        InvalidMessageException e = readRequestFailing("[\"REQ\",\"sub\",{\"search\":%s}]".formatted(search));

        assertThat(e.getMessage(), is("Expected property 'search' to be a string"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"1\"", "true", "null"})
    void itShouldFailToReadNonNumberKinds(String kind) {
        InvalidMessageException e = readRequestFailing("[\"REQ\",\"sub\",{\"kinds\":[%s]}]".formatted(kind));

        assertThat(e.getMessage(), is("Expected property 'kinds' to be an unsigned 32-bit integer"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "true", "null", "[]"})
    void itShouldFailToReadNonStringEventProperties(String value) {
        for (String property : new String[]{"id", "pubkey", "content", "sig"}) {
            String json = event("\"00\"", "[]").replace("\"%s\":".formatted(property), "\"%s\":%s,\"ignored\":".formatted(property, value));
            InvalidMessageException e = assertThrows(InvalidMessageException.class,
                    () -> JsonReader.fromJson(json, Event.newBuilder()), json);

            if (value.equals("null")) {
                assertThat(e.getMessage(), is("Missing property '%s'".formatted(property)));
            } else {
                assertThat(e.getMessage().startsWith("Expected property '%s' to be a".formatted(property)), is(true));
            }
        }
    }

    @Test
    void itShouldFailToReadNonStringMessages() {
        assertThat(readResponseFailing("[\"NOTICE\",1]").getMessage(), is("Expected message to be a string"));
        assertThat(readResponseFailing("[\"CLOSED\",\"sub\",null]").getMessage(), is("Expected message to be a string"));
        assertThat(readResponseFailing("[\"OK\",\"%s\",true,1]".formatted(EVENT_ID)).getMessage(), is("Expected message to be a string"));
        assertThat(readResponseFailing("[\"AUTH\",{}]").getMessage(), is("Expected challenge to be a string"));
    }

    @Test
    void itShouldFailToReadNonBooleanApproximate() {
        InvalidMessageException e = readResponseFailing("[\"COUNT\",\"sub\",{\"count\":1,\"approximate\":\"true\"}]");

        assertThat(e.getMessage(), is("Expected property 'approximate' to be a boolean"));
        assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
    }

    // --- hex: lowercase (the case cannot be told from the bytes), length not checked

    @Test
    void itShouldReadHexOfAnyLength() {
        Request request = JsonReader.fromJson("[\"REQ\",\"sub\",{\"ids\":[\"ab\",\"\"],\"authors\":[\"ab\"]}]", Request.newBuilder());

        Filter filter = request.getReq().getFilters(0);
        assertThat(filter.getIds().getValuesList(), is(java.util.List.of(ByteString.fromHex("ab"), ByteString.EMPTY)));
        assertThat(filter.getAuthors().getValues(0), is(ByteString.fromHex("ab")));

        Event event = JsonReader.fromJson(event("\"ab\"", "[]"), Event.newBuilder());
        assertThat(event.getId(), is(ByteString.fromHex("ab")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"xyz", "abc", "0x00", " ab", "AB", "aB"})
    void itShouldFailToReadInvalidHex(String hex) {
        InvalidMessageException ids = readRequestFailing("[\"REQ\",\"sub\",{\"ids\":[\"%s\"]}]".formatted(hex));
        assertThat(ids.getMessage(), is("Expected 'ids[0]' to be a lowercase hex string"));

        InvalidMessageException id = assertThrows(InvalidMessageException.class,
                () -> JsonReader.fromJson(event("\"%s\"".formatted(hex), "[]"), Event.newBuilder()));
        assertThat(id.getMessage(), is("Expected property 'id' to be a lowercase hex string"));
        assertThat(id.getEventId(), is(Optional.empty()));

        InvalidMessageException ok = readResponseFailing("[\"OK\",\"%s\",true,\"\"]".formatted(hex));
        assertThat(ok.getMessage(), is("Expected event id to be a lowercase hex string"));
        assertThat(ok.getEventId(), is(Optional.empty()));
    }

    // --- REQ and COUNT without filters

    @Test
    void itShouldReadReqAndCountWithoutFilters() {
        assertThat(JsonReader.fromJson("[\"REQ\",\"s\"]", Request.newBuilder()), is(Request.newBuilder()
                .setReq(ReqRequest.newBuilder().setId("s"))
                .build()));
        assertThat(JsonReader.fromJson("[\"COUNT\",\"s\"]", Request.newBuilder()), is(Request.newBuilder()
                .setCount(CountRequest.newBuilder().setId("s"))
                .build()));
    }

    // --- integral floats

    @ParameterizedTest
    @ValueSource(strings = {"1.0", "1e3", "1E3", "1.000e3", "10e-1", "0.0", "-0.0", "1000"})
    void itShouldReadIntegralFloats(String number) {
        long expected = new java.math.BigDecimal(number).longValueExact();
        String filter = "{\"kinds\":[%1$s],\"since\":%1$s,\"until\":%1$s,\"limit\":%1$s}".formatted(number);

        Filter parsed = JsonReader.fromJson("[\"REQ\",\"sub\",%s]".formatted(filter), Request.newBuilder()).getReq().getFilters(0);

        assertThat(parsed, is(Filter.newBuilder()
                .setKinds(KindList.newBuilder().addValues((int) expected))
                .setSince(expected)
                .setUntil(expected)
                .setLimit((int) expected)
                .build()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.5", "10.0000000000000001", "1e-3", "-1.0", "1e1000000000", "1e-1000000000", "1e2147483647", "10e2147483646", "1.8446744073709551616e19"})
    void itShouldFailToReadNonIntegralOrOutOfRangeFloats(String number) {
        for (String property : new String[]{"since", "until", "limit"}) {
            InvalidMessageException e = readRequestFailing("[\"REQ\",\"sub\",{\"%s\":%s}]".formatted(property, number));
            assertThat(e.getMessage().startsWith("Expected property '%s' to be an unsigned".formatted(property)), is(true));
        }
        InvalidMessageException kinds = readRequestFailing("[\"REQ\",\"sub\",{\"kinds\":[%s]}]".formatted(number));
        assertThat(kinds.getMessage(), is("Expected property 'kinds' to be an unsigned 32-bit integer"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1e2147483647", "10e2147483646", "100e2147483647", "1000e2147483646",
            "1e-2147483647", "-100e2147483647", "1e-2147483648", "1e2147483648"})
    void itShouldFailCleanlyOnExtremeExponents(String number) {
        // neither the range check nor stripping trailing zeros (100e2147483647) may overflow
        for (String json : new String[]{
                "[\"REQ\",\"sub\",{\"limit\":%s}]".formatted(number),
                "[\"REQ\",\"sub\",{\"kinds\":[%s]}]".formatted(number)}) {
            InvalidMessageException e = readRequestFailing(json);
            if (!e.getMessage().equals("Invalid JSON")) {
                // a number the parser accepts is rejected by the reader, with context
                assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
            }
        }
        readResponseFailing("[\"COUNT\",\"sub\",{\"count\":%s}]".formatted(number));
        assertThrows(InvalidMessageException.class,
                () -> JsonReader.fromJson(event("\"00\"", "[]").replace("\"created_at\":1", "\"created_at\":" + number), Event.newBuilder()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0e2147483647", "0e-2147483647", "0.000", "-0e5"})
    void itShouldReadZeroWithExtremeExponents(String number) {
        Request request = JsonReader.fromJson("[\"REQ\",\"sub\",{\"limit\":%s,\"kinds\":[%s]}]".formatted(number, number),
                Request.newBuilder());

        assertThat(request.getReq().getFilters(0).getLimit(), is(0));
        assertThat(request.getReq().getFilters(0).getKinds().getValues(0), is(0));
    }

    @Test
    void itShouldReadMaxUnsigned64BitIntegerWrittenAsFloat() {
        Event event = JsonReader.fromJson(event("\"00\"", "[]")
                .replace("\"created_at\":1", "\"created_at\":1.8446744073709551615e19"), Event.newBuilder());

        assertThat(event.getCreatedAt(), is(-1L));
    }

    @Test
    void itShouldFailCleanlyOnDeepNesting() {
        String json = "[".repeat(100_000) + "]".repeat(100_000);

        assertThat(readRequestFailing(json).getMessage(), is("Invalid JSON"));
    }

    @Test
    void itShouldFailToReadIntegralFloatsOutOfUnsigned32BitRange() {
        assertThat(readRequestFailing("[\"REQ\",\"sub\",{\"limit\":4294967296.0}]").getMessage(),
                is("Expected property 'limit' to be an unsigned 32-bit integer"));
        assertThat(readRequestFailing("[\"REQ\",\"sub\",{\"kinds\":[4.294967296e9]}]").getMessage(),
                is("Expected property 'kinds' to be an unsigned 32-bit integer"));
    }

    @Test
    void itShouldReadIntegralFloatsAsUnsigned64BitValues() {
        Filter filter = JsonReader.fromJson("[\"REQ\",\"sub\",{\"since\":1.8446744073709551615e19}]", Request.newBuilder())
                .getReq().getFilters(0);
        assertThat(filter.getSince(), is(-1L));

        readRequestFailing("[\"REQ\",\"sub\",{\"since\":1.8446744073709551616e19}]");
    }

    // --- errors

    // --- message types this library does not model

    @ParameterizedTest
    @ValueSource(strings = {"NEG-OPEN", "req", "Event", "KIND_NOT_SET", " "})
    void itShouldReadUnknownMessageTypes(String type) {
        String json = "[\"%s\",\"sub\",{\"a\":[1,null]},\"6100\"]".formatted(type);
        UnknownMessage expected = UnknownMessage.newBuilder().setType(type).setJson(json).build();

        Request request = JsonReader.fromJson(json, Request.newBuilder());
        assertThat(request.getKindCase(), is(Request.KindCase.UNKNOWN));
        assertThat(request.getUnknown(), is(expected));

        Response response = JsonReader.fromJson(json, Response.newBuilder());
        assertThat(response.getKindCase(), is(Response.KindCase.UNKNOWN));
        assertThat(response.getUnknown(), is(expected));
    }

    @Test
    void itShouldKeepUnknownMessageAsSent() {
        // the JSON is kept as it was sent (without surrounding whitespace), not reformatted
        String json = "[ \"NEG-MSG\" , \"sub\", \"\\u0061\" ]";

        Response response = JsonReader.fromJson(" \n" + json + "\t", Response.newBuilder());

        assertThat(response.getUnknown().getJson(), is(json));
        assertThat(JsonWriter.toJson(response), is(json));
    }

    @Test
    void itShouldReadModelledTypesOfTheOtherDirectionAsUnknown() {
        // e.g. a relay receiving a relay message from a client
        assertThat(JsonReader.fromJson("[\"NOTICE\",\"hello\"]", Request.newBuilder()).getUnknown().getType(), is("NOTICE"));
        assertThat(JsonReader.fromJson("[\"REQ\",\"sub\"]", Response.newBuilder()).getUnknown().getType(), is("REQ"));
    }

    @Test
    void itShouldWriteUnknownMessages() {
        Request request = Request.newBuilder()
                .setUnknown(UnknownMessage.newBuilder()
                        .setType("NEG-OPEN")
                        .setJson("[\"NEG-OPEN\",\"sub\",{},\"6100\"]"))
                .build();
        assertThat(JsonWriter.toJson(request), is("[\"NEG-OPEN\",\"sub\",{},\"6100\"]"));

        // the JSON is written unchecked, e.g. to test how a relay handles invalid messages
        Request invalid = Request.newBuilder()
                .setUnknown(UnknownMessage.newBuilder().setType("X").setJson("not json"))
                .build();
        assertThat(JsonWriter.toJson(invalid), is("not json"));

        Response typeOnly = Response.newBuilder()
                .setUnknown(UnknownMessage.newBuilder().setType("NEG-ERR"))
                .build();
        assertThat(JsonWriter.toJson(typeOnly), is("[\"NEG-ERR\"]"));
    }

    @Test
    void itShouldRejectTrailingContentOfUnknownMessages() {
        InvalidMessageException e = readRequestFailing("[\"NEG-OPEN\",\"sub\"] x");

        assertThat(e.getMessage(), is("Unexpected trailing content"));
        assertThat(e.getType(), is(Optional.of("NEG-OPEN")));
        // an unknown message type gives no meaning to its other elements
        assertThat(e.getSubscriptionId(), is(Optional.empty()));
    }

    // --- errors

    @Test
    void itShouldFailToReadUppercaseHexOfEvents() {
        String event = """
                {"id":"%s","pubkey":"AB","created_at":1,"kind":1,"tags":[],"content":"","sig":"00"}""".formatted(EVENT_ID);
        InvalidMessageException e = assertThrows(InvalidMessageException.class, () -> JsonReader.fromJson(event, Event.newBuilder()));
        assertThat(e.getMessage(), is("Expected property 'pubkey' to be a lowercase hex string"));
        assertThat(e.getEventId(), is(Optional.of(EVENT_ID)));
    }

    // the event id is exposed only if it can be sent back as it is (e.g. in an OK message)
    @ParameterizedTest
    @ValueSource(strings = {"uppercase", "short", "long", "number"})
    void itShouldNotExposeNonCanonicalEventIds(String kind) {
        String id = switch (kind) {
            case "uppercase" -> "\"" + EVENT_ID.toUpperCase(Locale.ROOT) + "\"";
            case "short" -> "\"ab\"";
            case "long" -> "\"" + EVENT_ID + "00\"";
            default -> "1";
        };
        String event = event(id, "[[]]");

        assertThat(readRequestFailing("[\"EVENT\",%s]".formatted(event)).getEventId(), is(Optional.empty()));
        assertThat(readRequestFailing("[\"AUTH\",%s]".formatted(event)).getEventId(), is(Optional.empty()));
        assertThat(readResponseFailing("[\"EVENT\",\"sub\",%s]".formatted(event)).getEventId(), is(Optional.empty()));
        assertThat(readResponseFailing("[\"OK\",%s,1,\"\"]".formatted(id)).getEventId(), is(Optional.empty()));
        assertThat(assertThrows(InvalidMessageException.class, () -> JsonReader.fromJson(event, Event.newBuilder())).getEventId(),
                is(Optional.empty()));
    }

    @Test
    void itShouldCarryContextOnTrailingContent() {
        InvalidMessageException req = readRequestFailing("[\"REQ\",\"sub\",{}] x");
        assertThat(req.getMessage(), is("Unexpected trailing content"));
        assertThat(req.getType(), is(Optional.of("REQ")));
        assertThat(req.getSubscriptionId(), is(Optional.of("sub")));

        InvalidMessageException event = readRequestFailing("[\"EVENT\",%s]]".formatted(event("\"" + EVENT_ID + "\"", "[]")));
        assertThat(event.getType(), is(Optional.of("EVENT")));
        assertThat(event.getEventId(), is(Optional.of(EVENT_ID)));

        InvalidMessageException ok = readResponseFailing("[\"OK\",\"%s\",true,\"\"]{}".formatted(EVENT_ID));
        assertThat(ok.getType(), is(Optional.of("OK")));
        assertThat(ok.getEventId(), is(Optional.of(EVENT_ID)));

        InvalidMessageException eose = readResponseFailing("[\"EOSE\",\"sub\"] []");
        assertThat(eose.getSubscriptionId(), is(Optional.of("sub")));

        InvalidMessageException standaloneEvent = assertThrows(InvalidMessageException.class,
                () -> JsonReader.fromJson(event("\"" + EVENT_ID + "\"", "[]") + " {}", Event.newBuilder()));
        assertThat(standaloneEvent.getMessage(), is("Unexpected trailing content"));
        assertThat(standaloneEvent.getEventId(), is(Optional.of(EVENT_ID)));
    }

    @Test
    void itShouldFailCleanlyOnNullInput() {
        assertThat(readRequestFailing(null).getMessage(), is("Expected a JSON value"));
        assertThat(readResponseFailing(null).getMessage(), is("Expected a JSON value"));
        assertThat(assertThrows(InvalidMessageException.class, () -> JsonReader.fromJson(null, Event.newBuilder())).getMessage(),
                is("Expected a JSON value"));
        assertThat(assertThrows(InvalidMessageException.class, () -> JsonReader.fromJson(null, ProfileMetadata.newBuilder())).getMessage(),
                is("Expected a JSON value"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{}", "\"REQ\"", "1", "true"})
    void itShouldFailCleanlyOnNonArrayInput(String json) {
        assertThat(readRequestFailing(json).getMessage(), is("Expected message to be a JSON array"));
        assertThat(readResponseFailing(json).getMessage(), is("Expected message to be a JSON array"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[]", "\"x\"", "1"})
    void itShouldFailCleanlyOnNonObjectEvent(String json) {
        InvalidMessageException e = assertThrows(InvalidMessageException.class, () -> JsonReader.fromJson(json, Event.newBuilder()));
        assertThat(e.getMessage(), is("Expected event to be a JSON object"));

        InvalidMessageException partial = assertThrows(InvalidMessageException.class, () -> JsonReader.fromJsonPartial(json, Event.newBuilder()));
        assertThat(partial.getMessage(), is("Expected event to be a JSON object"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "not json", "[", "[\"REQ\",", "{\"a\":1,\"a\":2}"})
    void itShouldFailCleanlyOnInvalidJson(String json) {
        InvalidMessageException e = readRequestFailing(json);

        assertThat(e.getMessage(), is("Invalid JSON"));
    }

    @Test
    void itShouldFailToReadMessageWithNonStringType() {
        assertThat(readRequestFailing("[1]").getMessage(), is("Expected message type to be a string"));
        assertThat(readRequestFailing("[null]").getMessage(), is("Expected message type to be a string"));
        assertThat(readRequestFailing("[]").getMessage(), is("Missing message type"));
    }

    @Test
    void itShouldFailToReadMessageWithEmptyType() {
        assertThat(readRequestFailing("[\"\"]").getMessage(), is("Missing message type"));
        assertThat(readResponseFailing("[\"\",\"sub\"]").getMessage(), is("Missing message type"));
        assertThat(readRequestFailing("[\"\"]").getType(), is(Optional.empty()));
    }

    @Test
    void itShouldReportMissingElements() {
        assertThat(readRequestFailing("[\"EVENT\"]").getMessage(), is("Missing event"));
        assertThat(readRequestFailing("[\"REQ\"]").getMessage(), is("Missing subscription id"));
        assertThat(readRequestFailing("[\"CLOSE\"]").getMessage(), is("Missing subscription id"));
        assertThat(readResponseFailing("[\"OK\",\"%s\"]".formatted(EVENT_ID)).getMessage(), is("Missing OK success"));
        assertThat(readResponseFailing("[\"OK\",\"%s\",true]".formatted(EVENT_ID)).getMessage(), is("Missing message"));
        assertThat(readResponseFailing("[\"EVENT\",\"sub\"]").getMessage(), is("Missing event"));
        assertThat(readResponseFailing("[\"COUNT\",\"sub\"]").getMessage(), is("Missing count result"));
        assertThat(readResponseFailing("[\"AUTH\"]").getMessage(), is("Missing challenge"));
    }

    @Test
    void itShouldCarryContextOfRequests() {
        InvalidMessageException req = readRequestFailing("[\"REQ\",\"sub\",{\"kinds\":[\"1\"]}]");
        assertThat(req.getType(), is(Optional.of("REQ")));
        assertThat(req.getSubscriptionId(), is(Optional.of("sub")));
        assertThat(req.getEventId(), is(Optional.empty()));

        InvalidMessageException count = readRequestFailing("[\"COUNT\",\"sub\",1]");
        assertThat(count.getMessage(), is("Expected filter to be a JSON object"));
        assertThat(count.getType(), is(Optional.of("COUNT")));
        assertThat(count.getSubscriptionId(), is(Optional.of("sub")));

        InvalidMessageException close = readRequestFailing("[\"CLOSE\",1]");
        assertThat(close.getType(), is(Optional.of("CLOSE")));
        assertThat(close.getSubscriptionId(), is(Optional.empty()));

        InvalidMessageException auth = readRequestFailing("[\"AUTH\",%s]".formatted(event("\"" + EVENT_ID + "\"", "[[]]")));
        assertThat(auth.getMessage(), is("Expected 'tags[0]' to contain at least one string"));
        assertThat(auth.getType(), is(Optional.of("AUTH")));
        assertThat(auth.getEventId(), is(Optional.of(EVENT_ID)));
    }

    @Test
    void itShouldCarryContextOfResponses() {
        InvalidMessageException event = readResponseFailing("[\"EVENT\",\"sub\",%s]".formatted(event("\"" + EVENT_ID + "\"", "1")));
        assertThat(event.getMessage(), is("Expected property 'tags' to be an array"));
        assertThat(event.getType(), is(Optional.of("EVENT")));
        assertThat(event.getSubscriptionId(), is(Optional.of("sub")));
        assertThat(event.getEventId(), is(Optional.of(EVENT_ID)));

        InvalidMessageException ok = readResponseFailing("[\"OK\",\"%s\",\"true\",\"\"]".formatted(EVENT_ID));
        assertThat(ok.getType(), is(Optional.of("OK")));
        assertThat(ok.getEventId(), is(Optional.of(EVENT_ID)));

        InvalidMessageException eose = readResponseFailing("[\"EOSE\",null]");
        assertThat(eose.getType(), is(Optional.of("EOSE")));
        assertThat(eose.getSubscriptionId(), is(Optional.empty()));

        InvalidMessageException notice = readResponseFailing("[\"NOTICE\"]");
        assertThat(notice.getType(), is(Optional.of("NOTICE")));
    }

    @Test
    void itShouldCarryEventIdWhenReadingPartialEvent() {
        InvalidMessageException trailing = assertThrows(InvalidMessageException.class,
                () -> JsonReader.fromJsonPartial("{\"id\":\"%s\"} x".formatted(EVENT_ID), Event.newBuilder()));
        assertThat(trailing.getMessage(), is("Unexpected trailing content"));
        assertThat(trailing.getEventId(), is(Optional.of(EVENT_ID)));

        InvalidMessageException invalid = assertThrows(InvalidMessageException.class,
                () -> JsonReader.fromJsonPartial("{\"id\":\"%s\",\"kind\":\"1\"}".formatted(EVENT_ID), Event.newBuilder()));
        assertThat(invalid.getMessage(), is("Expected property 'kind' to be an unsigned 32-bit integer"));
        assertThat(invalid.getEventId(), is(Optional.of(EVENT_ID)));
    }

    @Test
    void itShouldCarryUnboundedContextValues() {
        // the message is bounded, the context values are input as sent
        String subscriptionId = "x".repeat(10_000);

        InvalidMessageException e = readRequestFailing("[\"REQ\",\"%s\",1]".formatted(subscriptionId));

        assertThat(e.getMessage(), is("Expected filter to be a JSON object"));
        assertThat(e.getSubscriptionId(), is(Optional.of(subscriptionId)));
    }

    @Test
    void itShouldCarryEventIdWhenReadingEvent() {
        InvalidMessageException e = assertThrows(InvalidMessageException.class,
                () -> JsonReader.fromJson(event("\"" + EVENT_ID + "\"", "[[1]]"), Event.newBuilder()));

        assertThat(e.getType(), is(Optional.empty()));
        assertThat(e.getEventId(), is(Optional.of(EVENT_ID)));
    }

    @Test
    void itShouldBeAnIllegalArgumentException() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson("[1]", Request.newBuilder()));

        assertThat(e instanceof InvalidMessageException, is(true));
    }

    // --- further cases

    @Test
    void itShouldIgnoreTagFilterWithoutName() {
        Filter filter = JsonReader.fromJson("[\"REQ\",\"sub\",{\"#\":[\"a\"],\"kinds\":[1]}]", Request.newBuilder())
                .getReq().getFilters(0);

        assertThat(filter, is(Filter.newBuilder().setKinds(KindList.newBuilder().addValues(1)).build()));
    }

    @Test
    void itShouldRemoveDuplicateIdsByValue() {
        Filter filter = JsonReader.fromJson("[\"REQ\",\"sub\",{\"ids\":[\"ab\",\"ab\"]}]", Request.newBuilder())
                .getReq().getFilters(0);

        assertThat(filter.getIds().getValuesList(), is(java.util.List.of(ByteString.fromHex("ab"))));
    }

    @Test
    void itShouldReportMissingEventIdOfOkResponse() {
        InvalidMessageException e = readResponseFailing("[\"OK\"]");

        assertThat(e.getMessage(), is("Missing event id"));
        assertThat(e.getType(), is(Optional.of("OK")));
        assertThat(e.getEventId(), is(Optional.empty()));
    }

    @Test
    void itShouldReadCountResultTypes() {
        Response nullApproximate = JsonReader.fromJson("[\"COUNT\",\"sub\",{\"count\":1,\"approximate\":null}]", Response.newBuilder());
        assertThat(nullApproximate.getCount().getResult().getApproximate(), is(false));

        Response approximate = JsonReader.fromJson("[\"COUNT\",\"sub\",{\"count\":1.0,\"approximate\":true}]", Response.newBuilder());
        assertThat(approximate.getCount().getResult(), is(CountResult.newBuilder().setCount(1).setApproximate(true).build()));

        InvalidMessageException hll = readResponseFailing("[\"COUNT\",\"sub\",{\"count\":1,\"hll\":\"xyz\"}]");
        assertThat(hll.getMessage(), is("Expected property 'hll' to be a lowercase hex string"));
        assertThat(hll.getSubscriptionId(), is(Optional.of("sub")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "true", "[]"})
    void itShouldFailToReadPartialEventWithNonStringProperties(String value) {
        for (String property : new String[]{"id", "pubkey", "content", "sig"}) {
            String json = "{\"%s\":%s}".formatted(property, value);

            InvalidMessageException e = assertThrows(InvalidMessageException.class,
                    () -> JsonReader.fromJsonPartial(json, Event.newBuilder()), json);

            assertThat(e.getMessage().startsWith("Expected property '%s' to be a".formatted(property)), is(true));
        }
    }

    @Test
    void itShouldFailToReadNonObjectProfileMetadata() {
        InvalidMessageException e = assertThrows(InvalidMessageException.class,
                () -> JsonReader.fromJson("[]", ProfileMetadata.newBuilder()));

        assertThat(e.getMessage(), is("Expected profile metadata to be a JSON object"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"#e", "#a\\nb\\u0000c", "#a\\u2028b", "#a\\u202eb", "#a😀b"})
    void itShouldNotQuoteTagFilterKeysInErrors(String key) {
        // keys are untrusted input of any length and content, so messages never contain them
        InvalidMessageException notArray = readRequestFailing("[\"REQ\",\"sub\",{\"%s\":5}]".formatted(key));
        InvalidMessageException notString = readRequestFailing("[\"REQ\",\"sub\",{\"%s\":[1]}]".formatted(key));

        assertThat(notArray.getMessage(), is("Expected tag filter values to be an array"));
        assertThat(notString.getMessage(), is("Expected tag filter values to be strings"));
    }

    @Test
    void itShouldNotQuoteLongTagFilterKeysInErrors() {
        InvalidMessageException e = readRequestFailing("[\"REQ\",\"sub\",{\"#%s\":5}]".formatted("x".repeat(40_000)));

        assertThat(e.getMessage(), is("Expected tag filter values to be an array"));
    }

    @Test
    void itShouldKeepTheOriginalKeyOfTagFilters() {
        Request request = JsonReader.fromJson("[\"REQ\",\"sub\",{\"#a\\u2028b\":[\"x\"]}]", Request.newBuilder());

        assertThat(request.getReq().getFilters(0).getTags(0).getName(), is("a\u2028b"));
    }

    @Test
    void itShouldAppendTagsWhenReadingCompleteEventIntoBuilder() {
        Event.Builder builder = Event.newBuilder().addTags(TagValue.newBuilder().setName("t").addValues("existing"));

        Event event = JsonReader.fromJson(event("\"00\"", "[[\"e\",\"new\"]]"), builder);

        assertThat(event.getTagsList(), is(java.util.List.of(
                TagValue.newBuilder().setName("t").addValues("existing").build(),
                TagValue.newBuilder().setName("e").addValues("new").build())));
    }

    @Test
    void itShouldReplaceTagsWhenReadingPartialEventIntoBuilder() {
        Event.Builder builder = Event.newBuilder().addTags(TagValue.newBuilder().setName("t").addValues("existing"));

        JsonReader.fromJsonPartial("{\"tags\":[[\"e\",\"new\"]]}", builder);

        assertThat(builder.getTagsList(), is(java.util.List.of(TagValue.newBuilder().setName("e").addValues("new").build())));
    }

    @Test
    void itShouldKeepTagsWhenReadingPartialEventWithoutTagsIntoBuilder() {
        TagValue existing = TagValue.newBuilder().setName("t").addValues("existing").build();
        Event.Builder builder = Event.newBuilder().addTags(existing);

        JsonReader.fromJsonPartial("{\"content\":\"GM\",\"tags\":[]}", builder);

        assertThat(builder.getTagsList(), is(java.util.List.of(existing)));
        assertThat(builder.getContent(), is("GM"));
    }

    @Test
    void itShouldNotCheckTrailingContentWithinStrings() {
        // brackets and escaped quotes inside strings do not end the message
        Request request = JsonReader.fromJson("[\"NEG-OPEN\",\"]\\\"]\"] ", Request.newBuilder());

        assertThat(request.getUnknown().getJson(), is("[\"NEG-OPEN\",\"]\\\"]\"]"));
    }

    @Test
    void itShouldReadDistinctFiltersOnce() {
        // equal filters are read once; filters that differ only in number notation are equal after reading
        Request request = JsonReader.fromJson("[\"REQ\",\"sub\",{\"limit\":1},{\"limit\":1},{\"limit\":1.0},{\"limit\":2}]",
                Request.newBuilder());

        assertThat(request.getReq().getFiltersList(), is(java.util.List.of(
                Filter.newBuilder().setLimit(1).build(),
                Filter.newBuilder().setLimit(2).build())));
    }

    @Test
    void itShouldReadFiltersThatOnlyDifferInKeyOrderOnce() {
        Request request = JsonReader.fromJson("[\"REQ\",\"sub\",{\"#e\":[\"a\"],\"#p\":[\"b\"]},{\"#p\":[\"b\"],\"#e\":[\"a\"]}]",
                Request.newBuilder());

        assertThat(request.getReq().getFiltersCount(), is(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[", "{\"a\":"})
    void itShouldRejectDeeplyNestedInput(String open) {
        // untrusted input must not exhaust the stack: the parser limits the nesting depth
        String json = "[\"NEG-OPEN\"," + open.repeat(100_000);

        InvalidMessageException request = readRequestFailing(json);
        InvalidMessageException response = readResponseFailing(json);
        InvalidMessageException event = assertThrows(InvalidMessageException.class,
                () -> JsonReader.fromJson(open.repeat(100_000), Event.newBuilder()));

        assertThat(request.getMessage(), is("Invalid JSON"));
        assertThat(response.getMessage(), is("Invalid JSON"));
        assertThat(event.getMessage(), is("Invalid JSON"));
    }
}
