package org.tbk.nostr.proto.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tbk.nostr.proto.ProfileMetadata;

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
    @CsvSource(delimiter = '|', value = {
            "{ \"name\" : 1 }                 | Expected property 'name' to be a string",
            "{ \"name\" : true }              | Expected property 'name' to be a string",
            "{ \"name\" : [ \"name\" ] }      | Expected property 'name' to be a string",
            "{ \"name\" : { } }               | Expected property 'name' to be a string",
            "{ \"display_name\" : 1 }         | Expected property 'display_name' to be a string",
            "{ \"lud16\" : 1.5 }              | Expected property 'lud16' to be a string",
            "{ \"bot\" : \"true\" }           | Expected property 'bot' to be a boolean",
            "{ \"bot\" : 1 }                  | Expected property 'bot' to be a boolean",
            "{ \"bot\" : [ true ] }           | Expected property 'bot' to be a boolean",
    })
    void itShouldFailOnInvalidPropertyType(String json, String message) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JsonReader.fromJson(json, ProfileMetadata.newBuilder()));

        assertThat(e.getMessage(), is(message));
    }
}
