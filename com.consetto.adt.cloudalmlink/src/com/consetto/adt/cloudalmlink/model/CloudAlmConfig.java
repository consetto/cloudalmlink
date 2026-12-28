package com.consetto.adt.cloudalmlink.model;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import com.consetto.adt.cloudalmlink.CloudAlmLinkConstants;

/**
 * Immutable configuration record for Cloud ALM connection settings.
 * Centralizes URL building logic that was previously duplicated across multiple classes.
 */
public record CloudAlmConfig(
		String tenant,
		String region,
		String clientId,
		String clientSecret
) {

	/**
	 * A single DNS label. Tenant and region become part of the host name that receives the
	 * client credentials, so anything else (".", "/", "#", "@") could redirect them elsewhere.
	 */
	private static final Pattern HOST_LABEL = Pattern.compile("[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?");

	/** The number of an extension landscape at the end of a region, e.g. "-004" in "eu10-004". */
	private static final Pattern LANDSCAPE_SUFFIX = Pattern.compile("-\\d+$");

	/**
	 * Checks if the configuration has all required fields populated.
	 *
	 * @return true if all required fields are non-empty
	 */
	public boolean isValid() {
		return hasConnectionSettings() && isNotEmpty(clientId) && isNotEmpty(clientSecret);
	}

	/**
	 * Checks if connection settings (tenant and region) are configured.
	 *
	 * @return true if tenant and region are non-empty, valid host name labels
	 */
	public boolean hasConnectionSettings() {
		return isHostLabel(tenant) && isHostLabel(region);
	}

	/**
	 * Names the Cloud ALM account a client secret belongs to, so that workspaces with different
	 * tenants or clients keep their own secret. Tenant and region are host name labels and
	 * compared without case; the client ID is kept as it is.
	 *
	 * @param tenant   The tenant, or null
	 * @param region   The region, or null
	 * @param clientId The OAuth client ID, or null
	 * @return The account name, e.g. "mycompany.eu10 sb-client!b123"
	 */
	public static String secretAccount(String tenant, String region, String clientId) {
		return lower(tenant) + "." + lower(region) + " " + (clientId == null ? "" : clientId.trim());
	}

	private static String lower(String value) {
		return value == null ? "" : value.trim().toLowerCase(java.util.Locale.ROOT);
	}

	/**
	 * Checks if a value can safely be used as one label of a host name.
	 *
	 * @param value The tenant or region
	 * @return true if the value is a single DNS label
	 */
	public static boolean isHostLabel(String value) {
		return value != null && HOST_LABEL.matcher(value).matches();
	}

	/**
	 * Builds the base Cloud ALM URL.
	 *
	 * @return The base URL (e.g., "https://tenant.eu10.alm.cloud.sap")
	 */
	public String baseUrl() {
		return "https://" + tenant + "." + region + CloudAlmLinkConstants.CLOUD_ALM_DOMAIN;
	}

	/**
	 * Builds the Cloud ALM Features API URL.
	 *
	 * @return The API URL (e.g., "https://tenant.eu10.alm.cloud.sap/api/calm-features/v1")
	 */
	public String apiUrl() {
		return baseUrl() + CloudAlmLinkConstants.FEATURES_API_PATH;
	}

	/**
	 * Builds the OAuth token endpoint URL. Tenants in an extension landscape such as "eu10-004" get
	 * their token from the main region, "eu10"; only Cloud ALM itself runs under the full region.
	 *
	 * @return The token URL (e.g., "https://tenant.authentication.eu10.hana.ondemand.com/oauth/token")
	 */
	public String tokenUrl() {
		String tokenRegion = LANDSCAPE_SUFFIX.matcher(region).replaceFirst("");
		return "https://" + tenant + ".authentication." + tokenRegion + CloudAlmLinkConstants.AUTH_DOMAIN + CloudAlmLinkConstants.OAUTH_TOKEN_PATH;
	}

	/**
	 * Builds the URL for a Cloud ALM feature.
	 *
	 * @param featureId The feature ID (e.g., "6-1234")
	 * @return The feature URL
	 */
	public String featureUrl(String featureId) {
		return baseUrl() + CloudAlmLinkConstants.FEATURE_LAUNCHPAD_FRAGMENT + featureId;
	}

	/**
	 * Builds the URL for a Cloud ALM task.
	 *
	 * @param taskId The task ID (e.g., "3-5678")
	 * @return The task URL
	 */
	public String taskUrl(String taskId) {
		return baseUrl() + CloudAlmLinkConstants.TASK_LAUNCHPAD_FRAGMENT + taskId;
	}

	/**
	 * Builds the URL for a Cloud ALM document. Unlike the pages of other items, the document page
	 * accepts only the UUID and answers a display ID (7-NNNN) with a type error.
	 *
	 * @param uuid The UUID of the document
	 * @return The document URL
	 */
	public String documentUrl(String uuid) {
		return baseUrl() + CloudAlmLinkConstants.DOCUMENT_LAUNCHPAD_FRAGMENT + uuid
				+ ")?layout=TwoColumnsMidExpanded";
	}

	/**
	 * Builds the Documents API URL that finds a document by its display ID.
	 *
	 * @param displayId The display ID (e.g., "7-9012")
	 * @return The API URL
	 */
	public String documentLookupUrl(String displayId) {
		return baseUrl() + CloudAlmLinkConstants.DOCUMENTS_API_PATH + "/Documents?$filter="
				+ URLEncoder.encode("displayId eq '" + displayId + "'", StandardCharsets.UTF_8).replace("+", "%20");
	}

	/**
	 * Builds the URL for a Cloud ALM library element.
	 *
	 * @param libraryId The library ID (e.g., "15-3456")
	 * @return The library URL
	 */
	public String libraryUrl(String libraryId) {
		return baseUrl() + CloudAlmLinkConstants.LIBRARY_LAUNCHPAD_FRAGMENT + libraryId + "')";
	}

	private static boolean isNotEmpty(String value) {
		return value != null && !value.isEmpty();
	}
}
