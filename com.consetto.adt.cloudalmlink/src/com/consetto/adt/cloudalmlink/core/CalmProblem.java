package com.consetto.adt.cloudalmlink.core;

/**
 * Why Cloud ALM gave no answer for a transport. Lets the transport view tell "this transport has
 * no feature" apart from "Cloud ALM could not be asked".
 * Free of Eclipse dependencies so that it is unit-tested directly (see the tests module).
 */
public enum CalmProblem {

	/** The token endpoint or the API refused the client ID or client secret. */
	CREDENTIALS("Check Cloud ALM credentials"),

	/** Cloud ALM could not be reached: wrong tenant or region, no network, VPN, timeout. */
	CONNECTION("Cloud ALM not reachable"),

	/** The ABAP project has its own Cloud ALM settings, but they are incomplete. */
	PROJECT_SETTINGS("Check Cloud ALM settings in the ABAP project's properties"),

	/** Any other answer; the Error Log has the details. */
	ERROR("Cloud ALM error, see Error Log");

	/** Shown in the Feature column instead of "No Feature" when the lookup failed. */
	public static final String NOT_RETRIEVED = "Not retrieved";

	private final String message;

	CalmProblem(String message) {
		this.message = message;
	}

	/** @return A short text for the user, e.g. for the Feature Title column */
	public String message() {
		return message;
	}

	/**
	 * Classifies the answer of the OAuth token endpoint. XSUAA answers 401 to an unknown client ID
	 * or a wrong secret, and 400 to a malformed client.
	 *
	 * @param status The HTTP status code
	 * @return null if a token was issued, otherwise the problem
	 */
	public static CalmProblem ofTokenStatus(int status) {
		if (status == 200) {
			return null;
		}
		return status == 400 || status == 401 || status == 403 ? CREDENTIALS : ERROR;
	}

	/**
	 * Classifies the answer of the Features API to a transport's parent lookup.
	 *
	 * @param status The HTTP status code
	 * @return null if the API answered (200: a feature, 204 or 404: none), otherwise the problem
	 */
	public static CalmProblem ofFeatureStatus(int status) {
		return switch (status) {
			case 200, 204, 404 -> null;
			case 401, 403 -> CREDENTIALS;
			default -> ERROR;
		};
	}
}
