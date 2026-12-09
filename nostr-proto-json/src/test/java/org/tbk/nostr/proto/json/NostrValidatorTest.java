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

class NostrValidatorTest {

    private static final NostrValidator<Request> MAX_ONE_FILTER = request ->
            request.getReq().getFiltersCount() > 1
                    ? List.of(new NostrViolation("Too many filters", "REQ", request.getReq().getId(), null))
                    : List.of();

    private static Request req(String subscriptionId, int filters) {
        ReqRequest.Builder req = ReqRequest.newBuilder().setId(subscriptionId);
        for (int i = 0; i < filters; i++) {
            req.addFilters(Filter.newBuilder().setLimit(i));
        }
        return Request.newBuilder().setReq(req).build();
    }

    private static List<String> messages(List<NostrViolation> violations) {
        return violations.stream().map(NostrViolation::message).toList();
    }

    @Test
    void itShouldAddCustomRulesToNip01Rules() {
        NostrValidator<Request> validator = Nip01Validator.requests().and(MAX_ONE_FILTER);

        assertThat(validator.validate(req("sub", 1)), is(empty()));
        assertThat(messages(validator.validate(req("sub", 2))), contains("Too many filters"));
        assertThat(messages(validator.validate(req("", 2))), contains(
                "Expected subscription id to be 1 to 64 characters",
                "Too many filters"));
    }

    @Test
    void itShouldRequireValidWithCustomRules() {
        NostrValidator<Request> validator = Nip01Validator.requests().and(MAX_ONE_FILTER);
        Request valid = req("sub", 1);

        assertThat(validator.requireValid(valid), is(valid));

        InvalidMessageException e = assertThrows(InvalidMessageException.class, () -> validator.requireValid(req("sub", 2)));
        assertThat(e.getMessage(), is("Too many filters"));
        assertThat(e.getType(), is(Optional.of("REQ")));
        assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
    }

    @Test
    void itShouldAcceptValidatorsOfSupertypes() {
        NostrValidator<Object> notNull = value -> value == null
                ? List.of(new NostrViolation("Missing value", null, null, null))
                : List.of();
        NostrValidator<Event> validator = Nip01Validator.events().and(notNull);

        assertThat(messages(validator.validate(Event.getDefaultInstance())), contains(
                "Expected event id to be 32 bytes",
                "Expected event pubkey to be 32 bytes",
                "Expected event sig to be 64 bytes"));
    }

    @Test
    void itShouldUseCustomValidatorsOnTheirOwn() {
        // e.g. a relay that does not apply the NIP-01 rules of this library
        NostrValidator<Event> textNotesOnly = event -> event.getKind() == 1
                ? List.of()
                : List.of(new NostrViolation("Only text notes are accepted", null, null, null));

        assertThat(textNotesOnly.validate(Event.newBuilder().setKind(1).build()), is(empty()));
        assertThat(messages(textNotesOnly.validate(Event.newBuilder().setKind(7).setId(ByteString.EMPTY).build())),
                contains("Only text notes are accepted"));
    }

    @Test
    void itShouldReturnUnmodifiableViolationsWhenCombined() {
        List<NostrViolation> violations = Nip01Validator.requests().and(MAX_ONE_FILTER).validate(req("", 2));

        assertThrows(UnsupportedOperationException.class, violations::clear);
    }

    @Test
    void itShouldMatchShortcuts() {
        Request request = req("", 1);
        Event event = Event.getDefaultInstance();

        assertThat(Nip01Validator.validate(request), is(Nip01Validator.requests().validate(request)));
        assertThat(Nip01Validator.validate(event), is(Nip01Validator.events().validate(event)));
    }
}
