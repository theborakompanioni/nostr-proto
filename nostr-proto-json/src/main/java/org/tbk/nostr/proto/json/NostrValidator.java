package org.tbk.nostr.proto.json;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates a value, e.g. a {@link org.tbk.nostr.proto.Request} or an {@link org.tbk.nostr.proto.Event},
 * and reports all violations.
 *
 * <p>Validators compose with {@link #and(NostrValidator)}, so additional rules (e.g. relay policy)
 * can be added to the NIP-01 rules of {@link Nip01Validator}:
 *
 * <pre>{@code
 * NostrValidator<Request> validator = Nip01Validator.requests()
 *         .and(request -> request.getReq().getFiltersCount() > 10
 *                 ? List.of(new NostrViolation("Too many filters", "filters", "REQ", request.getReq().getId(), null))
 *                 : List.of());
 *
 * Request request = validator.requireValid(JsonReader.fromJson(json, Request.newBuilder()));
 * }</pre>
 *
 * @param <T> the type of the validated value
 */
@FunctionalInterface
public interface NostrValidator<T> {

    /**
     * Validates the value.
     *
     * @param value the value to validate
     * @return the violations, empty if the value is valid
     */
    List<NostrViolation> validate(T value);

    /**
     * Returns a validator that reports the violations of this validator followed by those of the
     * other one.
     *
     * @param other the validator to apply as well
     * @return the combined validator
     */
    default NostrValidator<T> and(NostrValidator<? super T> other) {
        return value -> {
            List<NostrViolation> violations = new ArrayList<>(validate(value));
            violations.addAll(other.validate(value));
            return List.copyOf(violations);
        };
    }

    /**
     * Validates the value and returns it if it is valid.
     *
     * @param value the value to validate
     * @return the given value
     * @throws InvalidMessageException for the first violation
     */
    default T requireValid(T value) {
        List<NostrViolation> violations = validate(value);
        if (!violations.isEmpty()) {
            throw violations.getFirst().toException();
        }
        return value;
    }
}
