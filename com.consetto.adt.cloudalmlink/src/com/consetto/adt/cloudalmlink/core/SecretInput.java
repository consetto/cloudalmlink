package com.consetto.adt.cloudalmlink.core;

/**
 * The client secret on a settings page, together with the account it belongs to. Changing the
 * tenant, region or client ID hides a stored secret, so that the secret of one tenant is never
 * tested against or saved for another one just because the field still held it.
 * Free of Eclipse dependencies so that it is unit-tested directly (see the tests module).
 */
public final class SecretInput {

	private final String storedAccount;
	private final String storedSecret;
	private final String account;
	/** What the user typed, or null if the field was left alone. */
	private final String typed;

	private SecretInput(String storedAccount, String storedSecret, String account, String typed) {
		this.storedAccount = storedAccount;
		this.storedSecret = storedSecret;
		this.account = account;
		this.typed = typed;
	}

	/**
	 * Starts with the secret that is stored for an account.
	 *
	 * @param account The account, see CloudAlmConfig#secretAccount
	 * @param secret  Its secret, or empty if none is stored
	 * @return The input
	 */
	public static SecretInput stored(String account, String secret) {
		return new SecretInput(account, secret == null ? "" : secret, account, null);
	}

	/** @return The input after the user edited the secret */
	public SecretInput typed(String text) {
		return new SecretInput(storedAccount, storedSecret, account, text);
	}

	/** @return The input after the user edited the tenant, region or client ID */
	public SecretInput forAccount(String newAccount) {
		return new SecretInput(storedAccount, storedSecret, newAccount, typed);
	}

	/** @return What the secret field shows */
	public String text() {
		if (typed != null) {
			return typed;
		}
		return account.equals(storedAccount) ? storedSecret : "";
	}

	/** @return true if the user edited the secret, so it has to be saved; empty then removes it */
	public boolean isTyped() {
		return typed != null;
	}

	/** @return true if the account was changed and no secret entered, so one may already be stored */
	public boolean isUnknown() {
		return typed == null && !account.equals(storedAccount);
	}
}
