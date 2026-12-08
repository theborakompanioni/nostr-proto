package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbk.nostr.proto.ProfileMetadata;
import tools.jackson.jr.private_.JacksonException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JsonReaderProfileMetadataTest {

    private static ProfileMetadata.Builder prefilledBuilder() {
        return ProfileMetadata.newBuilder()
                .setName("name")
                .setAbout("about")
                .setBot(true);
    }

    @Test
    void itShouldKeepValuesWhenPropertiesAreNull() {
        ProfileMetadata metadata = JsonReader.fromJson("""
                { "name" : null, "about" : null, "bot" : null }
                """, prefilledBuilder());

        assertThat(metadata, is(prefilledBuilder().build()));
    }

    @Test
    void itShouldIgnoreNullValuesOnNewBuilder() {
        ProfileMetadata metadata = JsonReader.fromJson("""
                { "name" : null, "display_name" : "display name", "bot" : null }
                """, ProfileMetadata.newBuilder());

        assertThat(metadata, is(ProfileMetadata.newBuilder()
                .setDisplayName("display name")
                .build()));
    }

    @Test
    void itShouldOverwriteValuesWhenPropertiesArePresent() {
        ProfileMetadata metadata = JsonReader.fromJson("""
                { "name" : "other", "bot" : false }
                """, prefilledBuilder());

        assertThat(metadata.getName(), is("other"));
        assertThat(metadata.getAbout(), is("about"));
        assertThat(metadata.getBot(), is(false));
    }

    @Test
    void itShouldIgnoreUnknownProperties() {
        ProfileMetadata metadata = JsonReader.fromJson("""
                { "name" : "name", "unknown" : 1, "nested" : { "bot" : "true" } }
                """, ProfileMetadata.newBuilder());

        assertThat(metadata, is(ProfileMetadata.newBuilder().setName("name").build()));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"name\" : 1",
            "\"name\" : true",
            "\"name\" : [ \"other\" ]",
            "\"name\" : { }",
            "\"about\" : 1.5",
            "\"bot\" : \"false\"",
            "\"bot\" : 0",
            "\"bot\" : [ false ]",
            "\"bot\" : { }",
    })
    void itShouldIgnorePropertiesWithInvalidType(String invalidProperty) {
        ProfileMetadata metadata = JsonReader.fromJson("""
                { %s, "website" : "https://www.example.com" }
                """.formatted(invalidProperty), prefilledBuilder());

        assertThat(metadata, is(prefilledBuilder()
                .setWebsite("https://www.example.com")
                .build()));
    }

    @Test
    void itShouldFailOnMalformedJson() {
        assertThrows(JacksonException.class, () -> JsonReader.fromJson("not json", ProfileMetadata.newBuilder()));
        assertThrows(JacksonException.class, () -> JsonReader.fromJson("{ \"name\" : ", ProfileMetadata.newBuilder()));
    }

    @Test
    void itShouldFailOnNonObjectJson() {
        assertThrows(JacksonException.class, () -> JsonReader.fromJson("[ ]", ProfileMetadata.newBuilder()));
        assertThrows(JacksonException.class, () -> JsonReader.fromJson("\"name\"", ProfileMetadata.newBuilder()));
    }

    @Test
    void itShouldFailOnTrailingContent() {
        assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson("{ \"name\" : \"name\" } { }", ProfileMetadata.newBuilder()));
    }
}
