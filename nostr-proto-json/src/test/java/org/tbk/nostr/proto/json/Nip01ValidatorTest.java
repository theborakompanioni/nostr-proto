package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import org.junit.jupiter.api.Test;
import org.tbk.nostr.proto.*;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

class Nip01ValidatorTest {

    private static final String ID_HEX = "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e";
    private static final ByteString ID = ByteString.fromHex(ID_HEX);
    private static final ByteString SIG = ByteString.copyFrom(new byte[64]);

    private static Event.Builder validEvent() {
        return Event.newBuilder()
                .setId(ID)
                .setPubkey(ID)
                .setCreatedAt(1)
                .setKind(65535)
                .setSig(SIG);
    }

    private static List<String> messages(List<NostrViolation> violations) {
        return violations.stream().map(NostrViolation::message).toList();
    }

    @Test
    void itShouldAcceptValidEvent() {
        assertThat(Nip01Validator.validate(validEvent().build()), is(empty()));
        assertThat(Nip01Validator.validate(Request.newBuilder()
                .setEvent(EventRequest.newBuilder().setEvent(validEvent()))
                .build()), is(empty()));
    }

    @Test
    void itShouldReportInvalidEvent() {
        Event event = validEvent()
                .setId(ByteString.fromHex("ab"))
                .setPubkey(ByteString.EMPTY)
                .setKind(65536)
                .setSig(ID)
                .build();

        List<NostrViolation> violations = Nip01Validator.validate(event);

        assertThat(messages(violations), contains(
                "Expected event id to be 32 bytes",
                "Expected event pubkey to be 32 bytes",
                "Expected event kind to be between 0 and 65535",
                "Expected event sig to be 64 bytes"));
        assertThat(violations.getFirst(), is(new NostrViolation("Expected event id to be 32 bytes", "id", null, null, "ab")));
    }

    @Test
    void itShouldReportKindAboveIntegerMaxValue() {
        assertThat(messages(Nip01Validator.validate(validEvent().setKind(-1).build())),
                contains("Expected event kind to be between 0 and 65535"));
    }

    @Test
    void itShouldCarryTypeAndEventIdOfEventAndAuthRequests() {
        Event event = validEvent().setSig(ByteString.EMPTY).build();

        NostrViolation eventViolation = Nip01Validator.validate(Request.newBuilder()
                .setEvent(EventRequest.newBuilder().setEvent(event))
                .build()).getFirst();
        assertThat(eventViolation, is(new NostrViolation("Expected event sig to be 64 bytes", "event.sig", "EVENT", null, ID_HEX)));

        NostrViolation authViolation = Nip01Validator.validate(Request.newBuilder()
                .setAuth(AuthRequest.newBuilder().setEvent(event))
                .build()).getFirst();
        assertThat(authViolation, is(new NostrViolation("Expected event sig to be 64 bytes", "event.sig", "AUTH", null, ID_HEX)));
    }

    @Test
    void itShouldOmitEmptyEventId() {
        NostrViolation violation = Nip01Validator.validate(validEvent().clearId().build()).getFirst();

        assertThat(violation.eventId(), is((String) null));
    }

    @Test
    void itShouldAcceptValidReqAndCountRequests() {
        Filter filter = Filter.newBuilder()
                .setIds(IdList.newBuilder().addValues(ID))
                .setAuthors(IdList.newBuilder().addValues(ID))
                .setKinds(KindList.newBuilder().addValues(0).addValues(65535))
                .addTags(TagFilter.newBuilder().setName("e").addValues("not checked"))
                .build();

        assertThat(Nip01Validator.validate(Request.newBuilder()
                .setReq(ReqRequest.newBuilder().setId("sub").addFilters(filter))
                .build()), is(empty()));
        assertThat(Nip01Validator.validate(Request.newBuilder()
                .setCount(CountRequest.newBuilder().setId("sub").addFilters(filter))
                .build()), is(empty()));
    }

    @Test
    void itShouldReportInvalidFilters() {
        Request request = Request.newBuilder()
                .setReq(ReqRequest.newBuilder()
                        .setId("sub")
                        .addFilters(Filter.newBuilder()
                                .setIds(IdList.newBuilder().addValues(ID).addValues(ByteString.fromHex("ab"))))
                        .addFilters(Filter.newBuilder()
                                .setAuthors(IdList.newBuilder().addValues(ByteString.EMPTY))
                                .setKinds(KindList.newBuilder().addValues(1).addValues(65536).addValues(-1))))
                .build();

        List<NostrViolation> violations = Nip01Validator.validate(request);

        assertThat(messages(violations), contains(
                "Expected 'ids[1]' of filter 0 to be 32 bytes",
                "Expected 'authors[0]' of filter 1 to be 32 bytes",
                "Expected 'kinds[1]' of filter 1 to be between 0 and 65535",
                "Expected 'kinds[2]' of filter 1 to be between 0 and 65535"));
        assertThat(violations.stream().map(NostrViolation::path).toList(), contains(
                "filters[0].ids[1]",
                "filters[1].authors[0]",
                "filters[1].kinds[1]",
                "filters[1].kinds[2]"));
        for (NostrViolation violation : violations) {
            assertThat(violation.type(), is("REQ"));
            assertThat(violation.subscriptionId(), is("sub"));
            assertThat(violation.eventId(), is((String) null));
        }
    }

    @Test
    void itShouldNotCheckTagFilterValues() {
        // e.g. "#e" and "#p" values are a matter of relay policy
        Request request = Request.newBuilder()
                .setReq(ReqRequest.newBuilder()
                        .setId("sub")
                        .addFilters(Filter.newBuilder()
                                .addTags(TagFilter.newBuilder().setName("e").addValues("ab"))
                                .addTags(TagFilter.newBuilder().setName("p").addValues(""))))
                .build();

        assertThat(Nip01Validator.validate(request), is(empty()));
    }

    @Test
    void itShouldAcceptReqWithoutFilters() {
        assertThat(Nip01Validator.validate(Request.newBuilder()
                .setReq(ReqRequest.newBuilder().setId("sub"))
                .build()), is(empty()));
    }

    @Test
    void itShouldReportInvalidSubscriptionIdOfClose() {
        NostrViolation violation = Nip01Validator.validate(Request.newBuilder()
                .setClose(CloseRequest.newBuilder().setId(""))
                .build()).getFirst();

        assertThat(violation, is(new NostrViolation(
                "Expected subscription id to be 1 to 64 characters", "subscription_id", "CLOSE", "", null)));
    }

    @Test
    void itShouldReportMissingMessageType() {
        assertThat(Nip01Validator.validate(Request.getDefaultInstance()), contains(
                new NostrViolation("Missing message type", null, null, null, null)));
    }

    @Test
    void itShouldValidateReadMessages() {
        // the reader accepts what the validator rejects
        Request request = JsonReader.fromJson("[\"REQ\",\"\",{\"ids\":[\"ab\"]}]", Request.newBuilder());

        assertThat(messages(Nip01Validator.validate(request)), contains(
                "Expected subscription id to be 1 to 64 characters",
                "Expected 'ids[0]' of filter 0 to be 32 bytes"));
    }

    @Test
    void itShouldRequireValidRequest() {
        Request valid = Request.newBuilder().setClose(CloseRequest.newBuilder().setId("sub")).build();
        assertThat(Nip01Validator.requireValid(valid), is(valid));

        Request invalid = Request.newBuilder()
                .setCount(CountRequest.newBuilder().setId("sub").addFilters(Filter.newBuilder()
                        .setKinds(KindList.newBuilder().addValues(70000))))
                .build();
        InvalidMessageException e = assertThrows(InvalidMessageException.class, () -> Nip01Validator.requireValid(invalid));

        assertThat(e.getMessage(), is("Expected 'kinds[0]' of filter 0 to be between 0 and 65535"));
        assertThat(e.getType(), is(Optional.of("COUNT")));
        assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
        assertThat(e.getEventId(), is(Optional.empty()));
    }

    @Test
    void itShouldRequireValidEvent() {
        Event valid = validEvent().build();
        assertThat(Nip01Validator.requireValid(valid), is(valid));

        InvalidMessageException e = assertThrows(InvalidMessageException.class,
                () -> Nip01Validator.requireValid(validEvent().setPubkey(ByteString.EMPTY).build()));

        assertThat(e.getMessage(), is("Expected event pubkey to be 32 bytes"));
        assertThat(e.getType(), is(Optional.empty()));
        assertThat(e.getEventId(), is(Optional.of(ID_HEX)));
    }

    @Test
    void itShouldAcceptValidResponses() {
        List<Response> responses = List.of(
                Response.newBuilder().setEvent(EventResponse.newBuilder().setSubscriptionId("sub").setEvent(validEvent())).build(),
                Response.newBuilder().setOk(OkResponse.newBuilder().setEventId(ID).setSuccess(true)).build(),
                Response.newBuilder().setEose(EoseResponse.newBuilder().setSubscriptionId("sub")).build(),
                Response.newBuilder().setClosed(ClosedResponse.newBuilder().setSubscriptionId("sub")).build(),
                Response.newBuilder().setCount(CountResponse.newBuilder().setSubscriptionId("sub")).build(),
                Response.newBuilder().setNotice(NoticeResponse.newBuilder().setMessage("")).build(),
                Response.newBuilder().setAuth(AuthResponse.newBuilder().setChallenge("")).build());

        for (Response response : responses) {
            assertThat(response.toString(), Nip01Validator.validate(response), is(empty()));
            assertThat(Nip01Validator.requireValid(response), is(response));
        }
    }

    @Test
    void itShouldReportInvalidSubscriptionIdsOfResponses() {
        String tooLong = "x".repeat(65);
        List<Response> responses = List.of(
                Response.newBuilder().setEvent(EventResponse.newBuilder().setSubscriptionId(tooLong).setEvent(validEvent())).build(),
                Response.newBuilder().setEose(EoseResponse.newBuilder().setSubscriptionId(tooLong)).build(),
                Response.newBuilder().setClosed(ClosedResponse.newBuilder().setSubscriptionId(tooLong)).build(),
                Response.newBuilder().setCount(CountResponse.newBuilder().setSubscriptionId(tooLong)).build());

        for (Response response : responses) {
            List<NostrViolation> violations = Nip01Validator.responses().validate(response);
            assertThat(messages(violations), contains("Expected subscription id to be 1 to 64 characters"));
            assertThat(violations.getFirst().type(), is(response.getKindCase().name()));
            assertThat(violations.getFirst().subscriptionId(), is(tooLong));
        }
    }

    private static Response countResponse(int hllLength) {
        return Response.newBuilder().setCount(CountResponse.newBuilder()
                .setSubscriptionId("sub")
                .setResult(CountResult.newBuilder().setCount(1).setHll(ByteString.copyFrom(new byte[hllLength]))))
                .build();
    }

    @Test
    void itShouldAcceptCountResponseWithOrWithoutHll() {
        // NIP-45: hll is optional, and has 256 registers of one byte each
        assertThat(Nip01Validator.validate(countResponse(0)), is(empty()));
        assertThat(Nip01Validator.validate(countResponse(256)), is(empty()));
    }

    @Test
    void itShouldReportHllOfCountResponseWithOtherLength() {
        for (int length : new int[]{1, 255, 257}) {
            assertThat(Nip01Validator.validate(countResponse(length)), contains(
                    new NostrViolation("Expected hll to be 256 bytes", "result.hll", "COUNT", "sub", null)));
        }
    }

    @Test
    void itShouldReportSubscriptionIdBeforeHllOfCountResponse() {
        Response response = countResponse(1).toBuilder()
                .setCount(countResponse(1).getCount().toBuilder().setSubscriptionId(""))
                .build();

        assertThat(messages(Nip01Validator.validate(response)), contains(
                "Expected subscription id to be 1 to 64 characters", "Expected hll to be 256 bytes"));
    }

    @Test
    void itShouldReportInvalidEventOfEventResponse() {
        Response response = Response.newBuilder()
                .setEvent(EventResponse.newBuilder().setSubscriptionId("sub").setEvent(validEvent().setSig(ByteString.EMPTY)))
                .build();

        assertThat(Nip01Validator.validate(response), contains(
                new NostrViolation("Expected event sig to be 64 bytes", "event.sig", "EVENT", "sub", ID_HEX)));
    }

    @Test
    void itShouldReportInvalidEventIdOfOkResponse() {
        InvalidMessageException e = assertThrows(InvalidMessageException.class, () -> Nip01Validator.requireValid(Response.newBuilder()
                .setOk(OkResponse.newBuilder().setEventId(ByteString.fromHex("ab")))
                .build()));

        assertThat(e.getMessage(), is("Expected event id to be 32 bytes"));
        assertThat(e.getType(), is(Optional.of("OK")));
        // cannot be sent back as is
        assertThat(e.getEventId(), is(Optional.empty()));

        assertThat(Nip01Validator.validate(Response.newBuilder().setOk(OkResponse.getDefaultInstance()).build()), contains(
                new NostrViolation("Expected event id to be 32 bytes", "event_id", "OK", null, null)));
    }

    @Test
    void itShouldReportMissingMessageTypeOfResponse() {
        assertThat(Nip01Validator.validate(Response.getDefaultInstance()), contains(
                new NostrViolation("Missing message type", null, null, null, null)));
    }

    @Test
    void itShouldNotCheckUnknownMessages() {
        // NIP-01 does not cover them; whether they are accepted is up to the consumer
        UnknownMessage unknown = UnknownMessage.newBuilder().setType("NEG-OPEN").setJson("[\"NEG-OPEN\",\"\"]").build();

        assertThat(Nip01Validator.validate(Request.newBuilder().setUnknown(unknown).build()), is(empty()));
        assertThat(Nip01Validator.validate(Response.newBuilder().setUnknown(unknown).build()), is(empty()));
    }

    @Test
    void itShouldRejectUnknownMessagesWithCustomRule() {
        NostrValidator<Request> validator = Nip01Validator.requests().and(request -> request.hasUnknown()
                ? List.of(new NostrViolation("Unsupported message type", request.getUnknown().getType(), null, null))
                : List.of());

        Request request = JsonReader.fromJson("[\"NEG-OPEN\",\"sub\",{},\"6100\"]", Request.newBuilder());
        InvalidMessageException e = assertThrows(InvalidMessageException.class, () -> validator.requireValid(request));

        assertThat(e.getMessage(), is("Unsupported message type"));
        assertThat(e.getType(), is(Optional.of("NEG-OPEN")));
    }

    @Test
    void itShouldCountSubscriptionIdLengthInUtf16Units() {
        // like JavaScript's String.length: a character outside the BMP counts as two
        Request maxLength = Request.newBuilder().setClose(CloseRequest.newBuilder().setId("😀".repeat(32))).build();
        Request tooLong = Request.newBuilder().setClose(CloseRequest.newBuilder().setId("😀".repeat(32) + "x")).build();

        assertThat(Nip01Validator.validate(maxLength), is(empty()));
        assertThat(messages(Nip01Validator.validate(tooLong)), contains("Expected subscription id to be 1 to 64 characters"));
    }

    @Test
    void itShouldAcceptKindZero() {
        assertThat(Nip01Validator.validate(validEvent().setKind(0).build()), is(empty()));
    }

    @Test
    void itShouldReportViolationsOfEveryFilter() {
        Request request = Request.newBuilder()
                .setCount(CountRequest.newBuilder()
                        .setId("sub")
                        .addFilters(Filter.newBuilder().setAuthors(IdList.newBuilder().addValues(ByteString.EMPTY)))
                        .addFilters(Filter.newBuilder().setAuthors(IdList.newBuilder().addValues(ByteString.EMPTY))))
                .build();

        assertThat(messages(Nip01Validator.validate(request)), contains(
                "Expected 'authors[0]' of filter 0 to be 32 bytes",
                "Expected 'authors[0]' of filter 1 to be 32 bytes"));
    }

    @Test
    void itShouldNameThePathOfEachEventProperty() {
        Event invalid = Event.newBuilder().setKind(65536).build();

        assertThat(Nip01Validator.validate(invalid).stream().map(NostrViolation::path).toList(),
                contains("id", "pubkey", "kind", "sig"));
        assertThat(Nip01Validator.validate(Request.newBuilder()
                        .setEvent(EventRequest.newBuilder().setEvent(invalid))
                        .build()).stream().map(NostrViolation::path).toList(),
                contains("event.id", "event.pubkey", "event.kind", "event.sig"));
    }

    @Test
    void itShouldNameThePathOfSubscriptionIdsOfResponses() {
        Response response = Response.newBuilder()
                .setEvent(EventResponse.newBuilder().setSubscriptionId("").setEvent(validEvent()))
                .build();

        assertThat(Nip01Validator.validate(response), contains(
                new NostrViolation("Expected subscription id to be 1 to 64 characters", "subscription_id", "EVENT", "", ID_HEX)));
    }

    @Test
    void itShouldCreateViolationsWithoutPath() {
        NostrViolation violation = new NostrViolation("Too many filters", "REQ", "sub", null);

        assertThat(violation, is(new NostrViolation("Too many filters", null, "REQ", "sub", null)));
    }
}
