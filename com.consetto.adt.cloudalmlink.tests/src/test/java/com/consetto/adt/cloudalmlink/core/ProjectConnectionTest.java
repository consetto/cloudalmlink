package com.consetto.adt.cloudalmlink.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;

/**
 * Unit tests for {@link ProjectConnection}: a project uses its own settings or the workspace's,
 * and never sends a secret to a host it was not saved for.
 */
@DisplayName("ProjectConnection")
class ProjectConnectionTest {

	private static final CloudAlmConfig WORKSPACE = new CloudAlmConfig("mycompany", "eu10", "client", "workspace-secret");
	private static final Supplier<CloudAlmConfig> NOT_ASKED = () -> fail("must not use the workspace settings");
	private static final Function<String, String> NO_LOOKUP = account -> fail("must not look up a secret");

	@Test
	@DisplayName("should use the workspace settings without own settings")
	void shouldFallBackToWorkspace() {
		assertThat(ProjectConnection.NONE.resolve(() -> WORKSPACE, NO_LOOKUP)).isSameAs(WORKSPACE);
	}

	@Test
	@DisplayName("should use the workspace settings while own settings are switched off")
	void shouldIgnoreDisabledSettings() {
		var connection = new ProjectConnection(false, "customer-a", "eu20", "other");

		assertThat(connection.resolve(() -> WORKSPACE, NO_LOOKUP)).isSameAs(WORKSPACE);
	}

	@Test
	@DisplayName("should use only its own settings, with the secret of its own account")
	void shouldUseOwnSettings() {
		var secrets = Map.of("customer-a.eu20 other", "project-secret", "mycompany.eu10 client", "workspace-secret");
		var connection = new ProjectConnection(true, " customer-a ", "eu20", "other");

		CloudAlmConfig config = connection.resolve(NOT_ASKED, account -> secrets.getOrDefault(account, ""));

		assertThat(config).isEqualTo(new CloudAlmConfig("customer-a", "eu20", "other", "project-secret"));
		assertThat(config.isValid()).isTrue();
	}

	@Test
	@DisplayName("should not be valid when no secret is stored for its account")
	void shouldNotBorrowAnotherSecret() {
		var secrets = Map.of("mycompany.eu10 client", "workspace-secret");
		var connection = new ProjectConnection(true, "attacker", "eu10", "client");

		CloudAlmConfig config = connection.resolve(NOT_ASKED, account -> secrets.getOrDefault(account, ""));

		assertThat(config.clientSecret()).isEmpty();
		assertThat(config.isValid()).isFalse();
	}

	@ParameterizedTest(name = "tenant \"{0}\", region \"{1}\", client \"{2}\"")
	@CsvSource({
			"'', eu20, other",
			"customer-a, '', other",
			"customer-a, eu20, ''",
			"evil.example#, eu20, other",
			"customer-a, eu20/x, other" })
	@DisplayName("should not look up a secret for incomplete or invalid settings, nor use the workspace's")
	void shouldRefuseIncompleteSettings(String tenant, String region, String clientId) {
		CloudAlmConfig config = new ProjectConnection(true, tenant, region, clientId).resolve(NOT_ASKED, NO_LOOKUP);

		assertThat(config.isValid()).isFalse();
	}

	@Test
	@DisplayName("should not use the workspace settings for a project that cannot be read")
	void shouldNotFallBackForUnreadableProject() {
		CloudAlmConfig config = ProjectConnection.UNREADABLE.resolve(NOT_ASKED, NO_LOOKUP);

		assertThat(config.hasConnectionSettings()).isFalse();
	}

	@Test
	@DisplayName("should accept missing values")
	void shouldAcceptMissingValues() {
		assertThat(new ProjectConnection(false, null, null, null)).isEqualTo(ProjectConnection.NONE);
	}
}
