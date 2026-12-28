package com.consetto.adt.cloudalmlink.core;

import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * Reads the UUID of a document from the answer of the Cloud ALM Documents API.
 * Free of Eclipse dependencies so that it is unit-tested directly (see the tests module).
 */
public final class DocumentLookup {

	/** The UUID becomes part of a URL, so nothing else is accepted. */
	private static final Pattern UUID = Pattern.compile("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

	private DocumentLookup() {
	}

	/**
	 * Finds the UUID of a document.
	 *
	 * @param json      The answer of the API: a list of documents
	 * @param displayId The display ID of the document, e.g. "7-1234"
	 * @return The UUID, or null if the list does not contain the document
	 * @throws JsonParseException if the answer is not a list of documents or the UUID is not valid
	 */
	public static String findUuid(String json, String displayId) {
		for (JsonElement element : documents(JsonParser.parseString(json))) {
			if (element.isJsonObject() && displayId.equals(text(element.getAsJsonObject(), "displayId"))) {
				String uuid = text(element.getAsJsonObject(), "uuid");
				if (uuid == null || !UUID.matcher(uuid).matches()) {
					throw new JsonParseException("The document has no valid UUID");
				}
				return uuid;
			}
		}
		return null;
	}

	private static JsonArray documents(JsonElement root) {
		JsonElement list = root.isJsonObject() ? root.getAsJsonObject().get("value") : root;
		if (list == null || !list.isJsonArray()) {
			throw new JsonParseException("The answer is not a list of documents");
		}
		return list.getAsJsonArray();
	}

	private static String text(JsonObject document, String name) {
		JsonElement value = document.get(name);
		return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
	}
}
