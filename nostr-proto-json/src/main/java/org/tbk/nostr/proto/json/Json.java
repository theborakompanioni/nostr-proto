package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import com.google.protobuf.Descriptors;
import com.google.protobuf.Descriptors.FieldDescriptor;
import org.tbk.nostr.proto.CountResult;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.Filter;
import org.tbk.nostr.proto.IdList;
import org.tbk.nostr.proto.KindList;
import org.tbk.nostr.proto.TagFilter;
import org.tbk.nostr.proto.TagValue;
import org.tbk.nostr.proto.UnknownMessage;
import tools.jackson.jr.ob.JSON;
import tools.jackson.jr.ob.JSONComposer;
import tools.jackson.jr.ob.comp.ArrayComposer;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Shared JSON configuration and conversions between protobuf messages and JSON values.
 */
final class Json {

    private Json() {
        throw new UnsupportedOperationException();
    }

    private static final HexFormat HEX = HexFormat.of();

    static final JSON json = JSON.std
            .with(JSON.Feature.FAIL_ON_DUPLICATE_MAP_KEYS)
            // floats are read exactly, so that e.g. 10.0000000000000001 is not taken for an integer
            .with(JSON.Feature.USE_BIG_DECIMAL_FOR_FLOATS)
            .with(JSON.Feature.READ_ONLY)
            .with(JSON.Feature.PRESERVE_FIELD_ORDERING)
            .with(JSON.Feature.USE_DEFERRED_MAPS)
            .without(JSON.Feature.FORCE_REFLECTION_ACCESS)
            .without(JSON.Feature.PRETTY_PRINT_OUTPUT);

    /**
     * Parses a JSON value; {@code null} input, malformed JSON and trailing content after an array
     * or object are rejected (see {@link #assertNoTrailingContent(String)}).
     *
     * @throws InvalidMessageException if the input is not a single JSON value
     */
    static Object parse(String val) {
        Object value = parseFirstValue(val);
        assertNoTrailingContent(val);
        return value;
    }

    /**
     * Parses the first JSON value; {@code null} input and malformed JSON are rejected, trailing
     * content is not checked, so that callers can report it with the context of the value
     * (see {@link #assertNoTrailingContent(String)}).
     *
     * @throws InvalidMessageException if the input does not start with a JSON value
     */
    static Object parseFirstValue(String val) {
        if (val == null) {
            throw new InvalidMessageException("Expected a JSON value");
        }
        Object value;
        try {
            value = json.anyFrom(val);
        } catch (RuntimeException e) {
            // the parser's message may quote the input, so it is not used
            throw new InvalidMessageException("Invalid JSON", e);
        }
        return value;
    }

    /**
     * Parses a NIP-01 message, which is a JSON array; trailing content is not checked.
     */
    static List<Object> messageFrom(String val) {
        if (parseFirstValue(val) instanceof List<?> list) {
            @SuppressWarnings("unchecked")
            List<Object> message = (List<Object>) list;
            return message;
        }
        throw new InvalidMessageException("Expected message to be a JSON array");
    }

    static Map<String, Object> mapFrom(String val, String description) {
        return asJsonObject(parse(val), description);
    }

    /**
     * Returns the message type, the first element of the message.
     */
    static String messageTypeFrom(List<Object> message) {
        if (message.isEmpty()) {
            throw new InvalidMessageException("Missing message type");
        }
        if (message.getFirst() instanceof String type) {
            // no NIP defines an empty type, and an empty UnknownMessage type would equal an unset one
            if (type.isEmpty()) {
                throw new InvalidMessageException("Missing message type");
            }
            return type;
        }
        throw new InvalidMessageException("Expected message type to be a string");
    }

    /**
     * Returns a message of a type this library does not model, kept as it was sent.
     */
    static UnknownMessage unknownMessage(String type, String val) {
        return UnknownMessage.newBuilder()
                .setType(type)
                .setJson(val.strip())
                .build();
    }

    /**
     * Escapes lone surrogates of written JSON (e.g. {@code \ud800}), as they cannot be encoded in
     * UTF-8 and would be replaced with {@code ?} when sent, which changes the content and thus the
     * id of events; valid surrogate pairs are kept. Lone surrogates can only occur within strings,
     * so the result is the same JSON value.
     */
    static String escapeLoneSurrogates(String json) {
        StringBuilder sb = null;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (!Character.isSurrogate(c)) {
                if (sb != null) {
                    sb.append(c);
                }
            } else if (Character.isHighSurrogate(c) && i + 1 < json.length() && Character.isLowSurrogate(json.charAt(i + 1))) {
                if (sb != null) {
                    sb.append(c).append(json.charAt(i + 1));
                }
                i++;
            } else {
                if (sb == null) {
                    // copy lazily, so that output without lone surrogates is returned as is
                    sb = new StringBuilder(json.length() + 16).append(json, 0, i);
                }
                sb.append("\\u").append(HexFormat.of().toHexDigits(c));
            }
        }
        return sb != null ? sb.toString() : json;
    }

    private static final int MAX_QUOTE_LENGTH = 32;
    private static final Pattern UNPRINTABLE = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]");

    /**
     * Abbreviates input that is quoted in error messages, so that they stay short, and replaces
     * characters that could break or disguise log lines: control characters (e.g. newlines and
     * U+0085), format characters (e.g. the right-to-left override U+202E) and line and paragraph
     * separators (U+2028, U+2029).
     *
     * <p>The input is cut before it is scanned, so that long input stays cheap, and never within
     * a surrogate pair, which would leave a lone surrogate in the message.
     */
    static String abbreviate(String value) {
        if (value.length() <= MAX_QUOTE_LENGTH) {
            return UNPRINTABLE.matcher(value).replaceAll("?");
        }
        int end = Character.isHighSurrogate(value.charAt(MAX_QUOTE_LENGTH - 1)) ? MAX_QUOTE_LENGTH - 1 : MAX_QUOTE_LENGTH;
        return UNPRINTABLE.matcher(value.substring(0, end)).replaceAll("?") + "...";
    }

    /**
     * Returns the element at the given index of the message.
     *
     * @throws InvalidMessageException if the message has no such element
     */
    static Object element(List<Object> message, int index, String description) {
        if (message.size() <= index) {
            throw new InvalidMessageException("Missing %s".formatted(description));
        }
        return message.get(index);
    }

    /**
     * Returns the string element at the given index of the message, or {@code null} if there is none.
     */
    static String stringElementOrNull(List<Object> message, int index) {
        return message.size() > index && message.get(index) instanceof String value ? value : null;
    }

    /**
     * Returns the value as lowercase hex if it is a hex string, otherwise {@code null}.
     */
    static String hexOrNull(Object value) {
        if (value instanceof String hex) {
            try {
                return HEX.formatHex(HEX.parseHex(hex));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * Returns the id of the event if it is a hex string, otherwise {@code null}.
     */
    static String eventIdOrNull(Object event) {
        return event instanceof Map<?, ?> map ? hexOrNull(map.get(eventIdField.getJsonName())) : null;
    }

    /**
     * Returns the value as string; other JSON values are not converted.
     *
     * @throws InvalidMessageException if the value is not a string
     */
    static String stringFrom(Object value, String description) {
        if (value instanceof String string) {
            return string;
        }
        throw new InvalidMessageException("Expected %s to be a string".formatted(description));
    }

    /**
     * Returns the bytes of a hex string; its length is not checked.
     *
     * @throws InvalidMessageException if the value is not a hex string
     */
    static ByteString hexFrom(Object value, String description) {
        if (value instanceof String hex) {
            try {
                return ByteString.copyFrom(HEX.parseHex(hex));
            } catch (IllegalArgumentException e) {
                // fall through
            }
        }
        throw new InvalidMessageException("Expected %s to be a hex string".formatted(description));
    }

    static Map<String, Object> asJsonObject(Object value, String description) {
        if (value instanceof Map<?, ?>) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) value;
            return map;
        }
        throw new InvalidMessageException("Expected %s to be a JSON object".formatted(description));
    }

    static List<Object> asJsonArray(Object value, String name) {
        if (value instanceof List<?>) {
            @SuppressWarnings("unchecked")
            List<Object> list = (List<Object>) value;
            return list;
        }
        throw new InvalidMessageException("Expected property '%s' to be an array".formatted(name));
    }

    /**
     * Rejects content after the first JSON value, except whitespace. Only arrays and objects are
     * checked; a top-level scalar (e.g. {@code 1 2}) passes, so callers must require an array or
     * object.
     *
     * @throws InvalidMessageException if there is trailing content
     */
    static void assertNoTrailingContent(String val) {
        int end = findEndOfJsonValue(val);
        if (end < 0) {
            return;
        }

        for (int i = end + 1; i < val.length(); i++) {
            char c = val.charAt(i);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r') {
                throw new InvalidMessageException("Unexpected trailing content");
            }
        }
    }

    private static int findEndOfJsonValue(String val) {
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = 0; i < val.length(); i++) {
            char c = val.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }

            switch (c) {
                case '"' -> inString = true;
                case '[', '{' -> depth++;
                case ']', '}' -> {
                    depth--;
                    if (depth == 0) {
                        return i;
                    }
                }
                default -> {
                    // Other characters are not relevant for the structure.
                }
            }
        }
        return -1;
    }

    private static final Descriptors.Descriptor eventDescriptor = Event.getDescriptor();
    private static final FieldDescriptor eventIdField = eventDescriptor.findFieldByNumber(Event.ID_FIELD_NUMBER);
    private static final FieldDescriptor eventPubkeyField = eventDescriptor.findFieldByNumber(Event.PUBKEY_FIELD_NUMBER);
    private static final FieldDescriptor eventCreatedAtField = eventDescriptor.findFieldByNumber(Event.CREATED_AT_FIELD_NUMBER);
    private static final FieldDescriptor eventKindField = eventDescriptor.findFieldByNumber(Event.KIND_FIELD_NUMBER);
    private static final FieldDescriptor eventTagsField = eventDescriptor.findFieldByNumber(Event.TAGS_FIELD_NUMBER);
    private static final FieldDescriptor eventContentField = eventDescriptor.findFieldByNumber(Event.CONTENT_FIELD_NUMBER);
    private static final FieldDescriptor eventSigField = eventDescriptor.findFieldByNumber(Event.SIG_FIELD_NUMBER);

    private static final Descriptors.Descriptor filterDescriptor = Filter.getDescriptor();
    private static final FieldDescriptor filterIdsField = filterDescriptor.findFieldByNumber(Filter.IDS_FIELD_NUMBER);
    private static final FieldDescriptor filterAuthorsField = filterDescriptor.findFieldByNumber(Filter.AUTHORS_FIELD_NUMBER);
    private static final FieldDescriptor filterKindsField = filterDescriptor.findFieldByNumber(Filter.KINDS_FIELD_NUMBER);
    private static final FieldDescriptor filterSinceField = filterDescriptor.findFieldByNumber(Filter.SINCE_FIELD_NUMBER);
    private static final FieldDescriptor filterUntilField = filterDescriptor.findFieldByNumber(Filter.UNTIL_FIELD_NUMBER);
    private static final FieldDescriptor filterLimitField = filterDescriptor.findFieldByNumber(Filter.LIMIT_FIELD_NUMBER);
    private static final FieldDescriptor filterSearchField = filterDescriptor.findFieldByNumber(Filter.SEARCH_FIELD_NUMBER);

    private static final Descriptors.Descriptor countResultDescriptor = CountResult.getDescriptor();
    static final String countResultCountName = countResultDescriptor.findFieldByNumber(CountResult.COUNT_FIELD_NUMBER).getJsonName();
    static final String countResultApproximateName = countResultDescriptor.findFieldByNumber(CountResult.APPROXIMATE_FIELD_NUMBER).getJsonName();
    static final String countResultHllName = countResultDescriptor.findFieldByNumber(CountResult.HLL_FIELD_NUMBER).getJsonName();

    static Event eventFromMap(Map<String, Object> map, Event.Builder event) {
        List<FieldDescriptor> fields = Event.getDescriptor().getFields();
        for (FieldDescriptor field : fields) {
            Object value = map.get(field.getJsonName());
            if (value == null) {
                throw new InvalidMessageException("Missing property '%s'".formatted(field.getJsonName()));
            }
        }

        // tags are appended to the builder's tags, unlike when reading a partial event
        List<TagValue> tags = tagsFrom(map.get(eventTagsField.getJsonName()));

        return propertiesFromMap(map, event)
                .addAllTags(tags)
                .build();
    }

    static Event.Builder eventFromMapPartial(Map<String, Object> map, Event.Builder event) {
        propertiesFromMap(map, event);

        // tags replace the builder's tags, unless there are none
        List<TagValue> tags = tagsFrom(map.get(eventTagsField.getJsonName()));
        if (!tags.isEmpty()) {
            event.clearTags().addAllTags(tags);
        }
        return event;
    }

    /**
     * Reads all properties of an event except {@code tags}.
     */
    private static Event.Builder propertiesFromMap(Map<String, Object> map, Event.Builder event) {
        List<FieldDescriptor> fields = Event.getDescriptor().getFields();
        for (FieldDescriptor field : fields) {
            String name = field.getJsonName();
            Object value = map.get(name);
            if (value != null) {
                switch (field.getNumber()) {
                    case Event.ID_FIELD_NUMBER -> event.setId(hexFrom(value, propertyName(name)));
                    case Event.PUBKEY_FIELD_NUMBER -> event.setPubkey(hexFrom(value, propertyName(name)));
                    case Event.KIND_FIELD_NUMBER -> event.setKind(parseUnsignedInt(value, name));
                    case Event.CREATED_AT_FIELD_NUMBER -> event.setCreatedAt(parseUnsignedLong(value, name));
                    case Event.CONTENT_FIELD_NUMBER -> event.setContent(stringFrom(value, propertyName(name)));
                    case Event.SIG_FIELD_NUMBER -> event.setSig(hexFrom(value, propertyName(name)));
                    default -> {
                        // tags are read by the callers
                    }
                }
            }
        }
        return event;
    }

    private static String propertyName(String name) {
        return "property '%s'".formatted(name);
    }

    /**
     * Reads the raw JSON value of the {@code tags} property.
     *
     * <p>A {@code null} value is treated as an empty list. Otherwise, the value must be an array
     * of non-empty arrays of strings.
     *
     * @throws InvalidMessageException if the value is not an array of non-empty arrays of strings
     */
    private static List<TagValue> tagsFrom(Object value) {
        if (value == null) {
            return Collections.emptyList();
        }
        String name = eventTagsField.getJsonName();
        if (!(value instanceof List<?> tags)) {
            throw new InvalidMessageException("Expected property '%s' to be an array".formatted(name));
        }

        List<TagValue> result = new ArrayList<>(tags.size());
        for (int i = 0; i < tags.size(); i++) {
            if (!(tags.get(i) instanceof List<?> tag)) {
                throw new InvalidMessageException("Expected '%s[%d]' to be an array".formatted(name, i));
            }
            if (tag.isEmpty()) {
                // NIP-01: a tag is an array of one or more strings
                throw new InvalidMessageException("Expected '%s[%d]' to contain at least one string".formatted(name, i));
            }
            TagValue.Builder tagValue = TagValue.newBuilder();
            for (int j = 0; j < tag.size(); j++) {
                if (!(tag.get(j) instanceof String string)) {
                    throw new InvalidMessageException("Expected '%s[%d][%d]' to be a string".formatted(name, i, j));
                }
                if (j == 0) {
                    tagValue.setName(string);
                } else {
                    tagValue.addValues(string);
                }
            }
            result.add(tagValue.build());
        }
        return result;
    }

    /**
     * Returns the event as a map in NIP-01 property order, with byte fields as lowercase hex.
     */
    static Map<String, Object> eventAsMap(Event val) {
        // Keep the order defined by NIP-01 to make the serialized output deterministic.
        Map<String, Object> builder = new LinkedHashMap<>();
        builder.put(eventIdField.getJsonName(), HexFormat.of().formatHex(val.getId().toByteArray()));
        builder.put(eventPubkeyField.getJsonName(), HexFormat.of().formatHex(val.getPubkey().toByteArray()));
        // unsigned (uint64/uint32), like the serialization for signing
        builder.put(eventCreatedAtField.getJsonName(), unsignedNumber(val.getCreatedAt()));
        builder.put(eventKindField.getJsonName(), Integer.toUnsignedLong(val.getKind()));
        builder.put(eventTagsField.getJsonName(), listFromTags(val.getTagsList()));
        builder.put(eventContentField.getJsonName(), val.getContent());
        builder.put(eventSigField.getJsonName(), HexFormat.of().formatHex(val.getSig().toByteArray()));

        return Collections.unmodifiableMap(builder);
    }

    /**
     * Returns the {@code uint64} value as a non-negative number: a {@link Long} if it fits, otherwise a {@link BigInteger}.
     */
    static Number unsignedNumber(long value) {
        return value >= 0 ? value : new BigInteger(Long.toUnsignedString(value));
    }

    /**
     * Parses a {@code uint64} value, e.g. {@code 18446744073709551615} to {@code -1L}.
     *
     * <p>The value must be a JSON number with an integral value; integral floats such as
     * {@code 1.0} or {@code 1e3} are accepted, strings are not.
     *
     * @throws InvalidMessageException if the value is not an integer between 0 and 2^64-1, naming the property
     */
    static long parseUnsignedLong(Object value, String name) {
        BigInteger integer = integerOrNull(value);
        if (integer == null || integer.signum() < 0 || integer.bitLength() > 64) {
            throw invalidUnsigned(name, "64");
        }
        return integer.longValue();
    }

    /**
     * Parses a {@code uint32} value, e.g. {@code 4294967295} to {@code -1}.
     *
     * <p>The value must be a JSON number with an integral value; integral floats such as
     * {@code 1.0} or {@code 1e3} are accepted, strings are not.
     *
     * @throws InvalidMessageException if the value is not an integer between 0 and 2^32-1, naming the property
     */
    static int parseUnsignedInt(Object value, String name) {
        BigInteger integer = integerOrNull(value);
        if (integer == null || integer.signum() < 0 || integer.bitLength() > 32) {
            throw invalidUnsigned(name, "32");
        }
        return integer.intValue();
    }

    /**
     * Returns the JSON text of a read value, with whole numbers in plain form (e.g. {@code 1e3} and
     * {@code 1000.0} as {@code 1000}), as expected e.g. for the back-off of {@code rate-limited}.
     */
    static String jsonTextOf(Object value) {
        BigInteger integer = integerOrNull(value);
        return integer != null ? integer.toString() : json.asString(value);
    }

    private static final BigDecimal MAX_UINT64 = new BigDecimal("18446744073709551615");

    /**
     * Returns the value of a JSON number as integer, or {@code null} if it is not a number with an
     * integral value (or obviously out of range).
     */
    private static BigInteger integerOrNull(Object value) {
        return switch (value) {
            case Integer i -> BigInteger.valueOf(i);
            case Long l -> BigInteger.valueOf(l);
            case BigInteger i -> i;
            case BigDecimal d -> {
                // compare first: cheap even for extreme exponents (e.g. 1e2147483647), and it
                // rejects negative and too large values before any conversion could overflow
                if (d.signum() < 0 || d.compareTo(MAX_UINT64) > 0) {
                    yield null;
                }
                // the value is now small, so stripping zeros is safe; a remaining fraction is rejected
                BigDecimal stripped = d.stripTrailingZeros();
                yield stripped.scale() > 0 ? null : stripped.toBigIntegerExact();
            }
            case null, default -> null;
        };
    }

    private static InvalidMessageException invalidUnsigned(String name, String bits) {
        return new InvalidMessageException("Expected property '%s' to be an unsigned %s-bit integer".formatted(name, bits));
    }

    static List<List<String>> listFromTags(List<TagValue> tags) {
        return tags.stream()
                .map(it -> Stream.concat(Stream.of(it.getName()), it.getValuesList().stream()).toList())
                .toList();
    }

    static Filter filterFromMap(Map<String, Object> map, Filter.Builder builder) {
        // NIP-01: an empty list must not be treated as if it were absent, so a present list is
        // always set (even if empty) and an absent or null one is left unset.
        Optional<IdList> ids = Optional.ofNullable(map.get(filterIdsField.getJsonName()))
                .map(it -> asJsonArray(it, filterIdsField.getJsonName()))
                .map(it -> idListFrom(it, filterIdsField.getJsonName()));

        Optional<IdList> authors = Optional.ofNullable(map.get(filterAuthorsField.getJsonName()))
                .map(it -> asJsonArray(it, filterAuthorsField.getJsonName()))
                .map(it -> idListFrom(it, filterAuthorsField.getJsonName()));

        Optional<KindList> kinds = Optional.ofNullable(map.get(filterKindsField.getJsonName()))
                .map(it -> asJsonArray(it, filterKindsField.getJsonName()))
                .map(list -> KindList.newBuilder()
                        .addAllValues(list.stream()
                                .map(it -> parseUnsignedInt(it, filterKindsField.getJsonName()))
                                .distinct()
                                .toList())
                        .build());

        // NIP-01 only indexes single-letter tags, but other tag filters are kept as well: silently
        // dropping a condition would make the filter match more events than requested. Keys are
        // unique (duplicates are rejected when parsing), so each tag filter has its own name.
        List<TagFilter> tagFilters = new ArrayList<>();
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey();
            if (key.length() > 1 && key.startsWith("#") && entry.getValue() != null) {
                tagFilters.add(tagFilterFrom(key, entry.getValue()));
            }
        }

        // unsigned (uint64/uint32), like created_at and kind of events
        Optional<Long> since = Optional.ofNullable(map.get(filterSinceField.getJsonName()))
                .map(it -> parseUnsignedLong(it, filterSinceField.getJsonName()));

        Optional<Long> until = Optional.ofNullable(map.get(filterUntilField.getJsonName()))
                .map(it -> parseUnsignedLong(it, filterUntilField.getJsonName()));

        Optional<Integer> limit = Optional.ofNullable(map.get(filterLimitField.getJsonName()))
                .map(it -> parseUnsignedInt(it, filterLimitField.getJsonName()));

        Optional<String> search = Optional.ofNullable(map.get(filterSearchField.getJsonName()))
                .map(it -> stringFrom(it, propertyName(filterSearchField.getJsonName())));

        Filter.Builder filterBuilder = builder.addAllTags(tagFilters);

        ids.ifPresent(it -> filterBuilder.setIds(it));
        authors.ifPresent(it -> filterBuilder.setAuthors(it));
        kinds.ifPresent(it -> filterBuilder.setKinds(it));
        since.ifPresent(filterBuilder::setSince);
        until.ifPresent(filterBuilder::setUntil);
        limit.ifPresent(filterBuilder::setLimit);
        search.ifPresent(filterBuilder::setSearch);

        return filterBuilder.build();
    }

    /**
     * Returns the filter as a map. Unset lists and {@code since}/{@code until}/{@code limit} and an
     * empty search are omitted; lists that are set are written even if empty; tag filters are
     * written as {@code "#<name>"}.
     */
    static Map<String, Object> filterAsMap(Filter filter) {
        // Keep insertion order to make the serialized output deterministic.
        Map<String, Object> builder = new LinkedHashMap<>();

        if (filter.hasIds()) {
            builder.put(filterIdsField.getJsonName(), hexListOf(filter.getIds()));
        }
        if (filter.hasAuthors()) {
            builder.put(filterAuthorsField.getJsonName(), hexListOf(filter.getAuthors()));
        }
        if (filter.hasKinds()) {
            builder.put(filterKindsField.getJsonName(), filter.getKinds().getValuesList().stream()
                    .map(Integer::toUnsignedLong)
                    .toList());
        }

        // Preserve the order in which tags (and their values) were added.
        Map<String, Set<String>> tagFilters = new LinkedHashMap<>();
        for (TagFilter tag : filter.getTagsList()) {
            if (!tag.getName().isEmpty()) {
                tagFilters
                        .computeIfAbsent(tag.getName(), key -> new LinkedHashSet<>())
                        .addAll(tag.getValuesList());
            }
        }

        tagFilters.forEach((key, value) -> builder.put("#%s".formatted(key), value));

        if (filter.hasSince()) {
            builder.put(filterSinceField.getJsonName(), unsignedNumber(filter.getSince()));
        }
        if (filter.hasUntil()) {
            builder.put(filterUntilField.getJsonName(), unsignedNumber(filter.getUntil()));
        }
        if (filter.hasLimit()) {
            builder.put(filterLimitField.getJsonName(), Integer.toUnsignedLong(filter.getLimit()));
        }
        if (!filter.getSearch().isEmpty()) {
            builder.put(filterSearchField.getJsonName(), filter.getSearch());
        }

        return Collections.unmodifiableMap(builder);
    }

    /**
     * Reads a tag filter, e.g. {@code "#e": ["<id>"]}; duplicate values are dropped. The key is
     * untrusted input of any length, so it is only abbreviated (see {@link #abbreviate(String)})
     * when it is quoted in an error message.
     */
    private static TagFilter tagFilterFrom(String key, Object value) {
        if (!(value instanceof List<?> values)) {
            throw new InvalidMessageException("Expected property '%s' to be an array".formatted(abbreviate(key)));
        }
        Set<String> tagValues = new LinkedHashSet<>(values.size());
        for (int i = 0; i < values.size(); i++) {
            if (!(values.get(i) instanceof String tagValue)) {
                throw new InvalidMessageException("Expected '%s[%d]' to be a string".formatted(abbreviate(key), i));
            }
            tagValues.add(tagValue);
        }
        return TagFilter.newBuilder()
                .setName(key.substring(1))
                .addAllValues(tagValues)
                .build();
    }

    private static IdList idListFrom(List<Object> list, String name) {
        Set<ByteString> values = new LinkedHashSet<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            values.add(hexFrom(list.get(i), "'%s[%d]'".formatted(name, i)));
        }
        return IdList.newBuilder().addAllValues(values).build();
    }

    private static List<String> hexListOf(IdList list) {
        return list.getValuesList().stream()
                .map(it -> HexFormat.of().formatHex(it.toByteArray()))
                .toList();
    }

    /**
     * Writes a message of a type this library does not model: its JSON as-is, or {@code [<type>]}
     * if no JSON is set. The JSON is not checked, so anything can be sent, e.g. to test relays.
     */
    static String toJson(UnknownMessage val) {
        return val.getJson().isEmpty() ? toJsonArray(val.getType()) : val.getJson();
    }

    static String toJsonArray(String... values) {
        ArrayComposer<JSONComposer<String>> arrayComposer = json
                .composeString()
                .startArray();

        for (String it : values) {
            arrayComposer.add(it);
        }

        return arrayComposer.end().finish();
    }
}
