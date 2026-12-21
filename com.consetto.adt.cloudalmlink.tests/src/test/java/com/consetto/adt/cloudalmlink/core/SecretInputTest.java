package com.consetto.adt.cloudalmlink.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link SecretInput}: a stored secret stays with the account it belongs to.
 */
@DisplayName("SecretInput")
class SecretInputTest {

	private final SecretInput stored = SecretInput.stored("mycompany.eu10 client", "secret");

	@Test
	@DisplayName("should show the stored secret and not save it again")
	void shouldShowStoredSecret() {
		assertThat(stored.text()).isEqualTo("secret");
		assertThat(stored.isTyped()).isFalse();
		assertThat(stored.isUnknown()).isFalse();
	}

	@Test
	@DisplayName("should not carry a stored secret over to another account")
	void shouldHideSecretOfAnotherAccount() {
		SecretInput other = stored.forAccount("customer-a.eu10 client");

		assertThat(other.text()).isEmpty();
		assertThat(other.isUnknown()).isTrue();
		// Not typed: saving the page must not remove a secret already stored for that account
		assertThat(other.isTyped()).isFalse();
	}

	@Test
	@DisplayName("should show the stored secret again when the account is changed back")
	void shouldRestoreSecret() {
		SecretInput back = stored.forAccount("customer-a.eu10 client").forAccount("mycompany.eu10 client");

		assertThat(back.text()).isEqualTo("secret");
	}

	@Test
	@DisplayName("should keep a typed secret while the account is still being entered")
	void shouldKeepTypedSecret() {
		SecretInput typed = stored.typed("new").forAccount("customer-a.eu10 client");

		assertThat(typed.text()).isEqualTo("new");
		assertThat(typed.isTyped()).isTrue();
	}

	@Test
	@DisplayName("should treat an emptied field as a request to remove the secret")
	void shouldRemoveClearedSecret() {
		SecretInput cleared = stored.typed("");

		assertThat(cleared.isTyped()).isTrue();
		assertThat(cleared.text()).isEmpty();
	}
}
