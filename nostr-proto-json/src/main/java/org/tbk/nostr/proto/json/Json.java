package org.tbk.nostr.proto.json;

import com.google.protobuf.ByteString;
import com.google.protobuf.Descriptors;
import com.google.protobuf.Descriptors.FieldDescriptor;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.Filter;
import org.tbk.nostr.proto.IdList;
import org.tbk.nostr.proto.KindList;
import org.tbk.nostr.proto.TagFilter;
import org.tbk.nostr.proto.TagValue;
import tools.jackson.jr.ob.JSON;
import tools.jackson.jr.ob.JSONComposer;
import tools.jackson.jr.ob.comp.ArrayComposer;

import java.math.BigInteger;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Shared JSON configuration and conversions between protobuf messages and JSON values.
 */
final class Json {

    private Json() {
        throw new UnsupportedOperationException();
    }

    static final JSON json = JSON.std
            .with(JSON.Feature.FAIL_ON_DUPLICATE_MAP_KEYS)
            .with(JSON.Feature.READ_ONLY)
            .with(JSON.Feature.PRESERVE_FIELD_ORDERING)
            .with(JSON.Feature.USE_DEFERRED_MAPS)
            .without(JSON.Feature.FORCE_REFLECTION_ACCESS)
            .without(JSON.Feature.PRETTY_PRINT_OUTPUT);

    static final JSON jsonPretty = json
            .with(JSON.Feature.PRETTY_PRINT_OUTPUT);

    static Object[] arrayFrom(String val) {
        Object[] array = json.arrayFrom(val);
        assertNoTrailingContent(val);
        return array;
    }

    static Map<String, Object> mapFrom(String val) {
        Map<String, Object> map = json.mapFrom(val);
        assertNoTrailingContent(val);
        return map;
    }

    /**
     * Returns the subscription id; NIP-01 requires a non-empty string of at most 64 characters.
     *
     * @throws IllegalArgumentException if the value is not a valid subscription id
     */
    static String subscriptionIdFrom(Object value) {
        if (value instanceof String id) {
            return checkSubscriptionId(id);
        }
        throw invalidSubscriptionId();
    }

    /**
     * Checks the subscription id; NIP-01 requires a non-empty string of at most 64 characters.
     *
     * @throws IllegalArgumentException if the subscription id is invalid
     */
    static String checkSubscriptionId(String id) {
        if (id.isEmpty() || id.length() > 64) {
            throw invalidSubscriptionId();
        }
        return id;
    }

    private static IllegalArgumentException invalidSubscriptionId() {
        return new IllegalArgumentException("Expected subscription id to be a non-empty string of at most 64 characters");
    }

    static Map<String, Object> asJsonObject(Object value, String description) {
        if (value instanceof Map<?, ?>) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) value;
            return map;
        }
        throw new IllegalArgumentException("Expected %s to be a JSON object".formatted(description));
    }

    static List<Object> asJsonArray(Object value, String name) {
        if (value instanceof List<?>) {
            @SuppressWarnings("unchecked")
            List<Object> list = (List<Object>) value;
            return list;
        }
        throw new IllegalArgumentException("Expected property '%s' to be an array".formatted(name));
    }

    private static void assertNoTrailingContent(String val) {
        int end = findEndOfJsonValue(val);
        if (end < 0) {
            return;
        }

        for (int i = end + 1; i < val.length(); i++) {
            char c = val.charAt(i);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r') {
                throw new IllegalArgumentException("Unexpected trailing content");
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

    static Event eventFromMap(Map<String, Object> map, Event.Builder event) {
        List<FieldDescriptor> fields = Event.getDescriptor().getFields();
        for (FieldDescriptor field : fields) {
            Object value = map.get(field.getJsonName());
            if (value == null) {
                throw new IllegalArgumentException("Missing property '%s'".formatted(field.getJsonName()));
            }
        }

        List<List<String>> tags = tagListsFromValue(map.get(eventTagsField.getJsonName()));

        return event
                .setId(ByteString.fromHex(String.valueOf(map.get(eventIdField.getJsonName()))))
                .setPubkey(ByteString.fromHex(String.valueOf(map.get(eventPubkeyField.getJsonName()))))
                .setCreatedAt(parseUnsignedLong(map.get(eventCreatedAtField.getJsonName()), eventCreatedAtField.getJsonName()))
                .setKind(parseUnsignedInt(map.get(eventKindField.getJsonName()), eventKindField.getJsonName()))
                .addAllTags(tagsFromList(tags))
                .setContent(String.valueOf(map.get(eventContentField.getJsonName())))
                .setSig(ByteString.fromHex(String.valueOf(map.get(eventSigField.getJsonName()))))
                .build();
    }

    static Event.Builder eventFromMapPartial(Map<String, Object> map, Event.Builder event) {
        List<FieldDescriptor> fields = Event.getDescriptor().getFields();
        for (FieldDescriptor field : fields) {
            Object value = map.get(field.getJsonName());
            if (value != null) {
                switch (field.getJsonName()) {
                    case "id":
                        event.setId(ByteString.fromHex(String.valueOf(value)));
                        break;
                    case "pubkey":
                        event.setPubkey(ByteString.fromHex(String.valueOf(value)));
                        break;
                    case "kind":
                        event.setKind(parseUnsignedInt(value, "kind"));
                        break;
                    case "created_at":
                        event.setCreatedAt(parseUnsignedLong(value, "created_at"));
                        break;
                    case "content":
                        event.setContent(String.valueOf(value));
                        break;
                    case "sig":
                        event.setSig(ByteString.fromHex(String.valueOf(value)));
                        break;
                    default:
                        break;
                }
            }
        }

        List<List<String>> tags = tagListsFromValue(map.get(eventTagsField.getJsonName()));
        List<TagValue> tagsFromProto = List.copyOf(event.getTagsList());

        return event
                .clearTags()
                .addAllTags(!tags.isEmpty() ? tagsFromList(tags) : tagsFromProto);
    }

    /**
     * Validates the raw JSON value of the {@code tags} property.
     *
     * <p>A {@code null} value is treated as an empty list. Otherwise, the value must be an array
     * of non-empty arrays of strings.
     *
     * @throws IllegalArgumentException if the value is not an array of non-empty arrays of strings
     */
    private static List<List<String>> tagListsFromValue(Object value) {
        if (value == null) {
            return Collections.emptyList();
        }
        String name = eventTagsField.getJsonName();
        if (!(value instanceof List<?> tags)) {
            throw new IllegalArgumentException("Expected property '%s' to be an array".formatted(name));
        }

        List<List<String>> result = new ArrayList<>(tags.size());
        for (int i = 0; i < tags.size(); i++) {
            if (!(tags.get(i) instanceof List<?> tag)) {
                throw new IllegalArgumentException("Expected '%s[%d]' to be an array".formatted(name, i));
            }
            if (tag.isEmpty()) {
                // NIP-01: a tag is an array of one or more strings
                throw new IllegalArgumentException("Expected '%s[%d]' to contain at least one string".formatted(name, i));
            }
            List<String> tagValues = new ArrayList<>(tag.size());
            for (int j = 0; j < tag.size(); j++) {
                if (!(tag.get(j) instanceof String tagValue)) {
                    throw new IllegalArgumentException("Expected '%s[%d][%d]' to be a string".formatted(name, i, j));
                }
                tagValues.add(tagValue);
            }
            result.add(tagValues);
        }
        return result;
    }

    private static List<TagValue> tagsFromList(List<List<String>> tags) {
        return tags.stream()
                .map(it -> TagValue.newBuilder()
                        .setName(it.getFirst())
                        .addAllValues(it.stream().skip(1).toList())
                        .build())
                .toList();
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
     * @throws NumberFormatException if the value is not an integer between 0 and 2^64-1, naming the property
     */
    static long parseUnsignedLong(Object value, String name) {
        try {
            return Long.parseUnsignedLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw invalidUnsigned(name, "64", e);
        }
    }

    /**
     * Parses a {@code uint32} value, e.g. {@code 4294967295} to {@code -1}.
     *
     * @throws NumberFormatException if the value is not an integer between 0 and 2^32-1, naming the property
     */
    static int parseUnsignedInt(Object value, String name) {
        try {
            return Integer.parseUnsignedInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw invalidUnsigned(name, "32", e);
        }
    }

    private static NumberFormatException invalidUnsigned(String name, String bits, NumberFormatException cause) {
        // a NumberFormatException (an IllegalArgumentException) as before, but naming the property
        NumberFormatException e = new NumberFormatException(
                "Expected property '%s' to be an unsigned %s-bit integer".formatted(name, bits));
        e.initCause(cause);
        return e;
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
                .map(Json::idListFrom);

        Optional<IdList> authors = Optional.ofNullable(map.get(filterAuthorsField.getJsonName()))
                .map(it -> asJsonArray(it, filterAuthorsField.getJsonName()))
                .map(Json::idListFrom);

        Optional<KindList> kinds = Optional.ofNullable(map.get(filterKindsField.getJsonName()))
                .map(it -> asJsonArray(it, filterKindsField.getJsonName()))
                .map(list -> KindList.newBuilder()
                        .addAllValues(list.stream()
                                .map(it -> parseUnsignedInt(it, filterKindsField.getJsonName()))
                                .distinct()
                                .toList())
                        .build());

        // NIP-01 only indexes single-letter tags, but other tag filters are kept as well: silently
        // dropping a condition would make the filter match more events than requested.
        List<TagFilter> tagFilters = map.entrySet().stream()
                .filter(entry -> entry.getKey().length() > 1 && entry.getKey().startsWith("#"))
                .filter(entry -> entry.getValue() != null)
                .map(entry -> {
                    List<String> tagValues = asJsonArray(entry.getValue(), entry.getKey()).stream()
                            .map(String::valueOf)
                            .distinct()
                            .collect(Collectors.toList());

                    return TagFilter.newBuilder()
                            .setName(entry.getKey().substring(1))
                            .addAllValues(tagValues)
                            .build();
                }).distinct()
                .toList();

        // unsigned (uint64/uint32), like created_at and kind of events
        Optional<Long> since = Optional.ofNullable(map.get(filterSinceField.getJsonName()))
                .map(it -> parseUnsignedLong(it, filterSinceField.getJsonName()));

        Optional<Long> until = Optional.ofNullable(map.get(filterUntilField.getJsonName()))
                .map(it -> parseUnsignedLong(it, filterUntilField.getJsonName()));

        Optional<Integer> limit = Optional.ofNullable(map.get(filterLimitField.getJsonName()))
                .map(it -> parseUnsignedInt(it, filterLimitField.getJsonName()));

        Optional<String> search = Optional.ofNullable(map.get(filterSearchField.getJsonName()))
                .map(String::valueOf);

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

    private static IdList idListFrom(List<Object> list) {
        return IdList.newBuilder()
                .addAllValues(list.stream()
                        .map(String::valueOf)
                        .distinct()
                        .map(ByteString::fromHex)
                        .toList())
                .build();
    }

    private static List<String> hexListOf(IdList list) {
        return list.getValuesList().stream()
                .map(it -> HexFormat.of().formatHex(it.toByteArray()))
                .toList();
    }

    static String toJsonArray(JSON json, String... values) {
        ArrayComposer<JSONComposer<String>> arrayComposer = json
                .composeString()
                .startArray();

        for (String it : values) {
            arrayComposer.add(it);
        }

        return arrayComposer.end().finish();
    }
}
