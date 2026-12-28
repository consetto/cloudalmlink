package com.consetto.adt.cloudalmlink.core;

import java.util.function.Function;
import java.util.function.Supplier;

import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;

/**
 * The Cloud ALM connection an ABAP project may have instead of the workspace's.
 * Free of Eclipse dependencies so that it is unit-tested directly (see the tests module).
 *
 * @param enabled  Whether the project uses its own connection
 * @param tenant   The tenant, never null
 * @param region   The region, never null
 * @param clientId The OAuth client ID, never null
 */
public record ProjectConnection(boolean enabled, String tenant, String region, String clientId) {

	/** A project that uses the workspace settings. */
	public static final ProjectConnection NONE = new ProjectConnection(false, "", "", "");

	/**
	 * A closed or deleted project. Whether it has its own connection is not known, so it counts as
	 * incomplete and never gets the workspace settings.
	 */
	public static final ProjectConnection UNREADABLE = new ProjectConnection(true, "", "", "");

	public ProjectConnection {
		tenant = clean(tenant);
		region = clean(region);
		clientId = clean(clientId);
	}

	/**
	 * Returns the settings to use for the project: either all of its own or all of the workspace's,
	 * never a mix. Incomplete project settings give an invalid config, not the workspace's, so that
	 * nothing is looked up in the wrong tenant.
	 *
	 * <p>Project settings can come from someone else with an imported project. The secret is
	 * therefore only looked up for a valid host, under the exact account it was saved for.
	 *
	 * @param workspace    Returns the workspace settings; only asked if the project has none
	 * @param secretLookup Returns the secret of an account, see {@link CloudAlmConfig#secretAccount}
	 * @return The settings, never null
	 */
	public CloudAlmConfig resolve(Supplier<CloudAlmConfig> workspace, Function<String, String> secretLookup) {
		if (!enabled) {
			return workspace.get();
		}
		String secret = hasAccount() ? secretLookup.apply(account()) : "";
		return new CloudAlmConfig(tenant, region, clientId, secret);
	}

	/** @return The account the client secret belongs to, see {@link CloudAlmConfig#secretAccount} */
	public String account() {
		return CloudAlmConfig.secretAccount(tenant, region, clientId);
	}

	/** @return true if tenant, region and client ID are complete and valid, so a secret can belong to them */
	public boolean hasAccount() {
		return CloudAlmConfig.isHostLabel(tenant) && CloudAlmConfig.isHostLabel(region) && !clientId.isEmpty();
	}

	private static String clean(String value) {
		return value == null ? "" : value.trim();
	}
}
