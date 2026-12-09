package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.sameInstance;

class InvalidMessageExceptionTest {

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
                .withContext("REQ", "sub", "ab");

        assertThat(e.getMessage(), is("message"));
        assertThat(e.getCause(), is(sameInstance(cause)));
        assertThat(e.getType(), is(Optional.of("REQ")));
        assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
        assertThat(e.getEventId(), is(Optional.of("ab")));
    }

    @Test
    void itShouldKeepExistingContext() {
        InvalidMessageException e = new InvalidMessageException("message", "EVENT", "sub", "ab", null)
                .withContext("REQ", "other", "cd");

        assertThat(e.getType(), is(Optional.of("EVENT")));
        assertThat(e.getSubscriptionId(), is(Optional.of("sub")));
        assertThat(e.getEventId(), is(Optional.of("ab")));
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
