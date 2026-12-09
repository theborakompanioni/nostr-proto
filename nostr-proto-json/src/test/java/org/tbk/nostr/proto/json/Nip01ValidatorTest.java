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

    private static List<String> messages(List<Nip01Validator.Violation> violations) {
        return violations.stream().map(Nip01Validator.Violation::message).toList();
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

        List<Nip01Validator.Violation> violations = Nip01Validator.validate(event);

        assertThat(messages(violations), contains(
                "Expected event id to be 32 bytes",
                "Expected event pubkey to be 32 bytes",
                "Expected event kind to be between 0 and 65535",
                "Expected event sig to be 64 bytes"));
        assertThat(violations.getFirst(), is(new Nip01Validator.Violation("Expected event id to be 32 bytes", null, null, "ab")));
    }

    @Test
    void itShouldReportKindAboveIntegerMaxValue() {
        assertThat(messages(Nip01Validator.validate(validEvent().setKind(-1).build())),
                contains("Expected event kind to be between 0 and 65535"));
    }

    @Test
    void itShouldCarryTypeAndEventIdOfEventAndAuthRequests() {
        Event event = validEvent().setSig(ByteString.EMPTY).build();

        Nip01Validator.Violation eventViolation = Nip01Validator.validate(Request.newBuilder()
                .setEvent(EventRequest.newBuilder().setEvent(event))
                .build()).getFirst();
        assertThat(eventViolation, is(new Nip01Validator.Violation("Expected event sig to be 64 bytes", "EVENT", null, ID_HEX)));

        Nip01Validator.Violation authViolation = Nip01Validator.validate(Request.newBuilder()
                .setAuth(AuthRequest.newBuilder().setEvent(event))
                .build()).getFirst();
        assertThat(authViolation, is(new Nip01Validator.Violation("Expected event sig to be 64 bytes", "AUTH", null, ID_HEX)));
    }

    @Test
    void itShouldOmitEmptyEventId() {
        Nip01Validator.Violation violation = Nip01Validator.validate(validEvent().clearId().build()).getFirst();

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

        List<Nip01Validator.Violation> violations = Nip01Validator.validate(request);

        assertThat(messages(violations), contains(
                "Expected 'ids[1]' of filter 0 to be 32 bytes",
                "Expected 'authors[0]' of filter 1 to be 32 bytes",
                "Expected 'kinds[1]' of filter 1 to be between 0 and 65535",
                "Expected 'kinds[2]' of filter 1 to be between 0 and 65535"));
        for (Nip01Validator.Violation violation : violations) {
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
        Nip01Validator.Violation violation = Nip01Validator.validate(Request.newBuilder()
                .setClose(CloseRequest.newBuilder().setId(""))
                .build()).getFirst();

        assertThat(violation, is(new Nip01Validator.Violation(
                "Expected subscription id to be 1 to 64 characters", "CLOSE", "", null)));
    }

    @Test
    void itShouldReportMissingMessageType() {
        assertThat(messages(Nip01Validator.validate(Request.getDefaultInstance())), contains("Missing message type"));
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
}
