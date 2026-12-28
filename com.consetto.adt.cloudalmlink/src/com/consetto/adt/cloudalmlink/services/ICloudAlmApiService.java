package com.consetto.adt.cloudalmlink.services;

import com.consetto.adt.cloudalmlink.core.CalmProblem;
import com.consetto.adt.cloudalmlink.model.FeatureElement;

/**
 * Service interface for Cloud ALM API operations.
 * Abstracts the REST API communication for dependency injection and testing.
 */
public interface ICloudAlmApiService extends AutoCloseable {

	/**
	 * Fetches the Cloud ALM feature associated with a transport.
	 *
	 * @param transportId The transport request ID
	 * @return The feature element, or null if not found
	 */
	FeatureElement getFeature(String transportId);

	/**
	 * Finds the UUID of a document, which its page in Cloud ALM is addressed by.
	 *
	 * @param displayId The display ID, e.g. "7-1234"
	 * @return The UUID, or null if there is no such document or {@link #getProblem()} tells why it
	 *         could not be looked up
	 */
	String getDocumentUuid(String displayId);

	/**
	 * Tells why lookups returned null although the item may exist.
	 *
	 * @return The last problem with Cloud ALM, or null if every lookup got an answer
	 */
	CalmProblem getProblem();

	/**
	 * Checks if the service is properly configured and ready to make API calls.
	 *
	 * @return true if the service is configured
	 */
	boolean isConfigured();

	/**
	 * Closes the service and releases any resources.
	 */
	@Override
	void close();
}
