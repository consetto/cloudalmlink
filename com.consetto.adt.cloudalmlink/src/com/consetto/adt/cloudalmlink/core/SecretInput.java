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
	/** Whether the storage does not hold storedSecret yet. */
	private final boolean unsaved;
	private final String account;
	/** What the user typed, or null if the field was left alone. */
	private final String typed;

	private SecretInput(String storedAccount, String storedSecret, boolean unsaved, String account, String typed) {
		this.storedAccount = storedAccount;
		this.storedSecret = storedSecret;
		this.unsaved = unsaved;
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
		return new SecretInput(account, secret == null ? "" : secret, false, account, null);
	}

	/**
	 * Starts with a secret that belongs to an account but is not in the storage yet.
	 *
	 * @param account The account, see CloudAlmConfig#secretAccount
	 * @param secret  Its secret
	 * @return The input
	 */
	public static SecretInput unsaved(String account, String secret) {
		return new SecretInput(account, secret, true, account, null);
	}

	/** @return The input after the user edited the secret */
	public SecretInput typed(String text) {
		return new SecretInput(storedAccount, storedSecret, unsaved, account, text);
	}

	/**
	 * An emptied field asks to remove the secret of the account it was emptied for, so it does not
	 * carry over to another account.
	 *
	 * @return The input after the user edited the tenant, region or client ID
	 */
	public SecretInput forAccount(String newAccount) {
		boolean removal = typed != null && typed.isEmpty() && !newAccount.equals(account);
		return new SecretInput(storedAccount, storedSecret, unsaved, newAccount, removal ? null : typed);
	}

	/** @return What the secret field shows */
	public String text() {
		if (typed != null) {
			return typed;
		}
		return account.equals(storedAccount) ? storedSecret : "";
	}

	/** @return true if the user edited the secret */
	public boolean isTyped() {
		return typed != null;
	}

	/** @return true if the shown secret has to be saved for the account; an empty one removes it */
	public boolean needsSaving() {
		return typed != null || unsaved && account.equals(storedAccount);
	}

	/** @return true if the account was changed and no secret entered, so one may already be stored */
	public boolean isUnknown() {
		return typed == null && !account.equals(storedAccount);
	}
}
