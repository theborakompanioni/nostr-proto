package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.sameInstance;

class InvalidMessageExceptionTest {

    private static final String ID = "ab".repeat(32);

    @Test
    void itShouldHaveNoContextByDefault() {
        IllegalStateException cause = new IllegalStateException();
        InvalidMessageException e = new InvalidMessageException("message", cause);

        assertThat(e.getMessage(), is("message"));
        assertThat(e.getCause(), is(sameInstance(cause)));
        assertThat(e.getType(), is(Optional.empty()));
        assertThat(e.getSubscriptionId(), is(Optional.empty()));
        assertThat(e.getEventId(), is(Optional.empty()));
        assertThat(new InvalidMessageException("message").getCause(), is(nullValue()));
    }

    @Test
    void itShouldAddContext() {
        IllegalStateException cause = new IllegalStateException();
        InvalidMessageException e = new InvalidMessageException("message", cause)
                .withContext("REQ", "sub", ID);

        assertThat(e.getMessage(), is("message"));
        assertThat(e.getCause(), is(sameInstance(cause)));
        assertThat(e.getType(), is(Optional.of("REQ")));
        assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
        assertThat(e.getEventId(), is(Optional.of(ID)));
    }

    @Test
    void itShouldKeepExistingContext() {
        InvalidMessageException e = new InvalidMessageException("message", "EVENT", "sub", ID, null)
                .withContext("REQ", "other", "cd".repeat(32));

        assertThat(e.getType(), is(Optional.of("EVENT")));
        assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
        assertThat(e.getEventId(), is(Optional.of(ID)));
    }

    @Test
    void itShouldOnlyExposeEventIdsThatCanBeSentBack() {
        for (String eventId : new String[]{"ab", ID.toUpperCase(Locale.ROOT), ID + "00", "zz".repeat(32), ""}) {
            assertThat(eventId, new InvalidMessageException("message", "EVENT", null, eventId, null).getEventId(), is(Optional.empty()));
            assertThat(eventId, new InvalidMessageException("message").withContext("EVENT", null, eventId).getEventId(), is(Optional.empty()));
        }
    }

    @Test
    void itShouldKeepStackTraceWhenAddingContext() {
        InvalidMessageException original = new InvalidMessageException("message");

        assertThat(original.withContext("REQ", null, null).getStackTrace(), is(original.getStackTrace()));
    }

    @Test
    void itShouldBeFinal() {
        // withContext creates copies, which would lose the type of a subclass
        assertThat(Modifier.isFinal(InvalidMessageException.class.getModifiers()), is(true));
    }
}
