package com.consetto.adt.cloudalmlink.handlers;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.io.HttpClientConnectionManager;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.util.Timeout;

import com.consetto.adt.cloudalmlink.core.CalmIds;
import com.consetto.adt.cloudalmlink.core.CalmProblem;
import com.consetto.adt.cloudalmlink.core.DocumentLookup;
import com.consetto.adt.cloudalmlink.model.BearerToken;
import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.model.FeatureElement;
import com.consetto.adt.cloudalmlink.services.ICloudAlmApiService;
import com.consetto.adt.cloudalmlink.util.CloudAlmLinkLogger;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;

/**
 * Handles communication with the SAP Cloud ALM REST API.
 * Manages OAuth 2.0 Bearer Token authentication, feature retrieval and document lookup.
 * Implements ICloudAlmApiService for dependency injection and AutoCloseable for resource cleanup.
 */
public class CalmApiHandler implements ICloudAlmApiService {

	/** Transport IDs go into the request path, so only plain IDs like A4HK900020 are accepted. */
	private static final Pattern TRANSPORT_ID = Pattern.compile("[A-Za-z0-9]{1,20}");

	/** Without timeouts an unreachable host blocks the caller (today: the UI thread) indefinitely. */
	private static final Timeout CONNECT_TIMEOUT = Timeout.ofSeconds(10);
	private static final Timeout RESPONSE_TIMEOUT = Timeout.ofSeconds(30);

	private BearerToken token = null;
	/** Why the last token request failed, or null; a failed request is not repeated. */
	private CalmProblem tokenProblem = null;
	/** Why the last feature or document request failed, or null. */
	private CalmProblem problem = null;
	private final CloseableHttpClient httpClient;
	private final HttpClientConnectionManager connectionManager;
	private final CloudAlmConfig config;
	private HttpPost httpTokenPost = null;

	/**
	 * Sets up the OAuth token request configuration and connection pool.
	 *
	 * @param config The Cloud ALM configuration
	 */
	public CalmApiHandler(CloudAlmConfig config) {
		this.config = config;

		// Create connection pool for efficient HTTP connection management
		this.connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
				.setMaxConnTotal(10)
				.setMaxConnPerRoute(5)
				.setDefaultConnectionConfig(ConnectionConfig.custom()
						.setConnectTimeout(CONNECT_TIMEOUT)
						.setSocketTimeout(RESPONSE_TIMEOUT)
						.build())
				.build();
		this.httpClient = HttpClients.custom()
				.setConnectionManager(connectionManager)
				.setDefaultRequestConfig(RequestConfig.custom()
						.setConnectionRequestTimeout(CONNECT_TIMEOUT)
						.setResponseTimeout(RESPONSE_TIMEOUT)
						.build())
				.build();

		if (config.isValid()) {
			initializeTokenRequest();
		}
	}

	/**
	 * Initializes the HTTP POST request for OAuth token retrieval.
	 */
	private void initializeTokenRequest() {
		String base64Credentials = Base64.getEncoder()
				.encodeToString((config.clientId() + ":" + config.clientSecret()).getBytes(StandardCharsets.UTF_8));
		httpTokenPost = new HttpPost(config.tokenUrl());
		httpTokenPost.setHeader("Authorization", "Basic " + base64Credentials);
		httpTokenPost.setHeader("Content-Type", "application/x-www-form-urlencoded");
		httpTokenPost.setEntity(new StringEntity("grant_type=client_credentials"));
	}

	@Override
	public boolean isConfigured() {
		return config != null && config.isValid();
	}

	@Override
	public FeatureElement getFeature(String transportId) {
		if (!isConfigured()) {
			CloudAlmLinkLogger.logWarning("CalmApiHandler is not configured - cannot fetch feature");
			return null;
		}

		if (transportId == null || !TRANSPORT_ID.matcher(transportId).matches()) {
			CloudAlmLinkLogger.logWarning("Ignoring invalid transport ID: " + transportId);
			return null;
		}

		if (!ensureToken()) {
			return null;
		}

		// Build API URL for parent feature lookup
		String transportAPIUrl = config.apiUrl() + "/Transports/" + transportId
				+ "/parent?$expand=toWorkstream,toScope,toRelease,toTaskAssignments";
		HttpGet httpGet = new HttpGet(transportAPIUrl);

		// Set authorization header with Bearer token
		httpGet.setHeader("Authorization", "Bearer " + token.getToken());
		httpGet.setHeader("Accept", "application/json");

		try {
			return httpClient.execute(httpGet, response -> {
				int statusCode = response.getCode();
				CalmProblem statusProblem = CalmProblem.ofFeatureStatus(statusCode);
				if (statusProblem != null) {
					problem = statusProblem;
					CloudAlmLinkLogger.logWarning("Feature API returned status code: " + statusCode + " for transport " + transportId);
					return null;
				}
				if (statusCode != 200) {
					// 204 or 404: no feature is linked to the transport
					return null;
				}

				HttpEntity entity = response.getEntity();
				if (entity != null) {
					try (InputStream inputStream = entity.getContent()) {
						String content = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
						Gson gson = new Gson();
						return gson.fromJson(content, FeatureElement.class);
					}
				}
				return null;
			});
		} catch (IOException e) {
			problem = CalmProblem.CONNECTION;
			CloudAlmLinkLogger.logWarning("Failed to fetch feature for transport " + transportId + ": " + e);
			return null;
		} catch (JsonParseException e) {
			problem = CalmProblem.ERROR;
			CloudAlmLinkLogger.logWarning("Failed to read feature for transport " + transportId + ": " + e.getMessage());
			return null;
		}
	}

	@Override
	public String getDocumentUuid(String displayId) {
		if (!isConfigured()) {
			CloudAlmLinkLogger.logWarning("CalmApiHandler is not configured - cannot look up document");
			return null;
		}
		if (!CalmIds.isCalmId(displayId)) {
			CloudAlmLinkLogger.logWarning("Ignoring invalid document ID: " + displayId);
			return null;
		}
		if (!ensureToken()) {
			return null;
		}

		HttpGet httpGet = new HttpGet(config.documentLookupUrl(displayId));
		httpGet.setHeader("Authorization", "Bearer " + token.getToken());
		httpGet.setHeader("Accept", "application/json");
		try {
			return httpClient.execute(httpGet, response -> {
				int statusCode = response.getCode();
				HttpEntity entity = response.getEntity();
				if (statusCode != 200 || entity == null) {
					// A search answers 200 even if it finds nothing, so anything else is a problem
					problem = statusCode == 401 || statusCode == 403 ? CalmProblem.CREDENTIALS : CalmProblem.ERROR;
					CloudAlmLinkLogger.logWarning("Documents API returned status code: " + statusCode + " for document " + displayId);
					return null;
				}
				try (InputStream inputStream = entity.getContent()) {
					return DocumentLookup.findUuid(new String(inputStream.readAllBytes(), StandardCharsets.UTF_8), displayId);
				}
			});
		} catch (IOException e) {
			problem = CalmProblem.CONNECTION;
			CloudAlmLinkLogger.logWarning("Failed to look up document " + displayId + ": " + e);
			return null;
		} catch (JsonParseException e) {
			problem = CalmProblem.ERROR;
			CloudAlmLinkLogger.logWarning("Failed to read document " + displayId + ": " + e.getMessage());
			return null;
		}
	}

	/**
	 * Makes sure there is an OAuth token. A failed token request is not repeated for every item: it
	 * would fail the same way and log the same warning again.
	 *
	 * @return false if no token could be obtained
	 */
	private boolean ensureToken() {
		if ((token == null || !token.isValid()) && tokenProblem == null) {
			getOAuthToken();
		}
		return token != null;
	}

	@Override
	public CalmProblem getProblem() {
		return tokenProblem != null ? tokenProblem : problem;
	}

	/**
	 * Checks the settings: requests a token, then reads one feature, so that both the client
	 * credentials and the access to the Features API are tested.
	 *
	 * @return null if both worked, otherwise what failed, as a sentence for the user
	 */
	public String testConnection() {
		if (!isConfigured()) {
			return "Enter tenant, region, client ID and client secret first.";
		}
		try {
			int tokenStatus = requestToken();
			if (tokenStatus != 200) {
				return CalmProblem.ofTokenStatus(tokenStatus) == CalmProblem.CREDENTIALS
						? "Cloud ALM rejected the client ID or client secret (HTTP " + tokenStatus + ")."
						: "The token request failed with HTTP " + tokenStatus + ".";
			}
			if (token == null) {
				return "The token endpoint answered without a token.";
			}
		} catch (IOException | JsonParseException e) {
			return "Cannot get a token from " + config.tokenUrl() + ": " + e
					+ "\n\nCheck tenant, region and your network connection.";
		}

		HttpGet httpGet = new HttpGet(config.apiUrl() + "/Features?$top=1");
		httpGet.setHeader("Authorization", "Bearer " + token.getToken());
		httpGet.setHeader("Accept", "application/json");
		try {
			int status = httpClient.execute(httpGet, response -> response.getCode());
			if (status == 200) {
				return null;
			}
			if (CalmProblem.ofFeatureStatus(status) == CalmProblem.CREDENTIALS) {
				return "Client ID and client secret are valid, but the Features API refused access (HTTP " + status
						+ "). Check that the service key grants access to the Cloud ALM Features API.";
			}
			return "The Features API returned HTTP " + status + ".";
		} catch (IOException e) {
			return "Cannot reach " + config.apiUrl() + ": " + e;
		}
	}

	/**
	 * Obtains an OAuth 2.0 access token from the SAP authentication server.
	 * Token is cached and reused until expiration; a failure is remembered in tokenProblem.
	 */
	private void getOAuthToken() {
		if (httpTokenPost == null) {
			CloudAlmLinkLogger.logWarning("Token request not initialized - check configuration");
			return;
		}

		try {
			int statusCode = requestToken();
			tokenProblem = token == null && statusCode == 200 ? CalmProblem.ERROR : CalmProblem.ofTokenStatus(statusCode);
			if (tokenProblem == CalmProblem.CREDENTIALS) {
				CloudAlmLinkLogger.logWarning("Cloud ALM rejected the client ID or client secret (HTTP " + statusCode
						+ "). Check the settings under ABAP Development > Cloud ALM Link.");
			} else if (tokenProblem != null) {
				CloudAlmLinkLogger.logWarning("OAuth token request failed with status code: " + statusCode);
			}
		} catch (IOException e) {
			tokenProblem = CalmProblem.CONNECTION;
			CloudAlmLinkLogger.logWarning("Cannot reach the Cloud ALM token endpoint: " + e);
		} catch (JsonParseException e) {
			tokenProblem = CalmProblem.ERROR;
			CloudAlmLinkLogger.logError("OAuth authentication failed", e);
		}
	}

	/**
	 * Requests a token and keeps it if one was issued.
	 *
	 * @return The HTTP status code of the token endpoint
	 */
	private int requestToken() throws IOException {
		token = null;
		return httpClient.execute(httpTokenPost, response -> {
			int statusCode = response.getCode();
			HttpEntity entity = response.getEntity();
			if (statusCode == 200 && entity != null) {
				try (InputStream inputStream = entity.getContent()) {
					String content = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
					BearerToken rawToken = new Gson().fromJson(content, BearerToken.class);
					// Create new token with calculated expiration time
					token = BearerToken.withCalculatedExpiration(rawToken);
				}
			}
			return statusCode;
		});
	}

	/**
	 * Gets the current Cloud ALM configuration.
	 *
	 * @return The configuration
	 */
	public CloudAlmConfig getConfig() {
		return config;
	}

	/**
	 * Closes the HTTP client and releases all associated resources.
	 * Should be called when the handler is no longer needed.
	 */
	@Override
	public void close() {
		try {
			if (httpClient != null) {
				httpClient.close();
			}
		} catch (IOException e) {
			CloudAlmLinkLogger.logWarning("Error closing HTTP client: " + e.getMessage());
		}
		try {
			if (connectionManager != null) {
				connectionManager.close();
			}
		} catch (IOException e) {
			CloudAlmLinkLogger.logWarning("Error closing connection manager: " + e.getMessage());
		}
	}
}
