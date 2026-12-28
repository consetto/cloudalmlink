package com.consetto.adt.cloudalmlink.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.google.gson.JsonParseException;

/**
 * Unit tests for {@link DocumentLookup}. The UUID becomes part of a URL, so anything else must be
 * refused.
 */
@DisplayName("DocumentLookup")
class DocumentLookupTest {

	private static final String UUID = "00000000-1111-2222-3333-444444444444";

	private static String document(String uuid, String displayId) {
		return "{\"uuid\":\"" + uuid + "\",\"displayId\":\"" + displayId + "\",\"title\":\"Spec\"}";
	}

	private static String find(String documents) {
		return DocumentLookup.findUuid("{\"value\":[" + documents + "]}", "7-12");
	}

	@Test
	@DisplayName("should find the UUID of the document with the display ID")
	void shouldFindUuid() {
		assertThat(find(document("99999999-1111-2222-3333-444444444444", "7-120") + "," + document(UUID, "7-12")))
				.isEqualTo(UUID);
		assertThat(DocumentLookup.findUuid("[" + document(UUID, "7-12") + "]", "7-12")).isEqualTo(UUID);
	}

	@Test
	@DisplayName("should not return another document")
	void shouldNotReturnOtherDocument() {
		assertThat(find("")).isNull();
		assertThat(find(document(UUID, "7-120"))).isNull();
		assertThat(find("{\"uuid\":\"" + UUID + "\"}")).isNull();
	}

	@ParameterizedTest
	@DisplayName("should refuse a UUID that would change the URL")
	@ValueSource(strings = { "", "7-12", "x')", UUID + ")/x", "{" + UUID + "}" })
	void shouldRefuseInvalidUuid(String uuid) {
		assertThatThrownBy(() -> find(document(uuid, "7-12"))).isInstanceOf(JsonParseException.class);
	}

	@Test
	@DisplayName("should refuse a document without UUID")
	void shouldRefuseMissingUuid() {
		assertThatThrownBy(() -> find("{\"displayId\":\"7-12\"}")).isInstanceOf(JsonParseException.class);
		assertThatThrownBy(() -> find("{\"displayId\":\"7-12\",\"uuid\":null}")).isInstanceOf(JsonParseException.class);
	}

	@ParameterizedTest
	@DisplayName("should not report an unreadable answer as no document")
	@ValueSource(strings = { "", "{}", "null", "\"text\"", "{\"value\":null}", "{\"value\":{}}", "<html>" })
	void shouldRefuseOtherAnswers(String json) {
		assertThatThrownBy(() -> DocumentLookup.findUuid(json, "7-12")).isInstanceOf(JsonParseException.class);
	}
}
