package com.consetto.adt.cloudalmlink.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@link CloudAlmConfig}. Tenant and region become part of the host that receives
 * the client credentials, so anything but a single host-name label must be refused.
 */
@DisplayName("CloudAlmConfig")
class CloudAlmConfigTest {

	@ParameterizedTest
	@DisplayName("should accept real tenants and regions")
	@ValueSource(strings = { "mycompany", "eu10", "eu10-004", "a", "Tenant-1" })
	void shouldAcceptHostLabels(String value) {
		assertThat(CloudAlmConfig.isHostLabel(value)).isTrue();
	}

	@ParameterizedTest
	@DisplayName("should refuse values that change the host")
	@NullAndEmptySource
	@ValueSource(strings = { "evil.example#", "evil.example", "a/b", "user@evil", "-eu10", "eu10-", "eu 10", "eu10\n" })
	void shouldRefuseOtherValues(String value) {
		assertThat(CloudAlmConfig.isHostLabel(value)).isFalse();
	}

	@Test
	@DisplayName("should not be configured with a tenant that redirects the token request")
	void shouldNotBeValidWithInjectedTenant() {
		var config = new CloudAlmConfig("evil.example#", "eu10", "client", "secret");

		assertThat(config.isValid()).isFalse();
		assertThat(config.hasConnectionSettings()).isFalse();
	}

	@Test
	@DisplayName("should build the token URL on the SAP authentication domain")
	void shouldBuildTokenUrl() {
		var config = new CloudAlmConfig("mycompany", "eu10", "client", "secret");

		assertThat(config.isValid()).isTrue();
		assertThat(config.tokenUrl()).isEqualTo("https://mycompany.authentication.eu10.hana.ondemand.com/oauth/token");
		assertThat(config.apiUrl()).isEqualTo("https://mycompany.eu10.alm.cloud.sap/api/calm-features/v1");
	}

	@Test
	@DisplayName("should get the token of an extension landscape from its main region")
	void shouldBuildUrlsForExtensionLandscape() {
		var config = new CloudAlmConfig("mycompany", "eu10-004", "client", "secret");

		assertThat(config.tokenUrl()).isEqualTo("https://mycompany.authentication.eu10.hana.ondemand.com/oauth/token");
		assertThat(config.baseUrl()).isEqualTo("https://mycompany.eu10-004.alm.cloud.sap");
		assertThat(config.apiUrl()).isEqualTo("https://mycompany.eu10-004.alm.cloud.sap/api/calm-features/v1");
		assertThat(config.featureUrl("6-1234")).startsWith("https://mycompany.eu10-004.alm.cloud.sap/")
				.endsWith("6-1234");
	}

	@ParameterizedTest
	@DisplayName("should only drop a numeric landscape suffix from the token region")
	@ValueSource(strings = { "eu10", "us21", "eu10-abc", "eu10-004a" })
	void shouldKeepOtherTokenRegions(String region) {
		assertThat(new CloudAlmConfig("mycompany", region, "client", "secret").tokenUrl())
				.isEqualTo("https://mycompany.authentication." + region + ".hana.ondemand.com/oauth/token");
	}

	@Test
	@DisplayName("should give each tenant, region and client its own secret account")
	void shouldSeparateSecretAccounts() {
		String account = CloudAlmConfig.secretAccount("mycompany", "eu10", "sb-client!b1");

		assertThat(account).isEqualTo("mycompany.eu10 sb-client!b1");
		assertThat(CloudAlmConfig.secretAccount("other", "eu10", "sb-client!b1")).isNotEqualTo(account);
		assertThat(CloudAlmConfig.secretAccount("mycompany", "us10", "sb-client!b1")).isNotEqualTo(account);
		assertThat(CloudAlmConfig.secretAccount("mycompany", "eu10", "sb-client!b2")).isNotEqualTo(account);
	}

	@Test
	@DisplayName("should ignore case and spaces of tenant and region, but not of the client ID")
	void shouldNormaliseHostLabelsOnly() {
		assertThat(CloudAlmConfig.secretAccount(" MyCompany", "EU10 ", " sb-client!b1 "))
				.isEqualTo("mycompany.eu10 sb-client!b1");
		assertThat(CloudAlmConfig.secretAccount("mycompany", "eu10", "SB-Client!b1"))
				.isNotEqualTo(CloudAlmConfig.secretAccount("mycompany", "eu10", "sb-client!b1"));
	}

	@Test
	@DisplayName("should accept missing settings")
	void shouldAcceptMissingSettings() {
		assertThat(CloudAlmConfig.secretAccount(null, null, null)).isEqualTo(". ");
	}

	@Test
	@DisplayName("should address a document by its UUID, without quotes")
	void shouldBuildDocumentUrls() {
		var config = new CloudAlmConfig("mycompany", "eu10", "client", "secret");

		assertThat(config.documentUrl("00000000-1111-2222-3333-444444444444")).isEqualTo(
				"https://mycompany.eu10.alm.cloud.sap/launchpad#DocumentationObject-manage?sap-ui-app-id-hint=com.sap.calm.imp.sd.docu.ui&/Documents(00000000-1111-2222-3333-444444444444)?layout=TwoColumnsMidExpanded");
		assertThat(config.documentLookupUrl("7-1234")).isEqualTo(
				"https://mycompany.eu10.alm.cloud.sap/api/calm-documents/v1/Documents?$filter=displayId%20eq%20%277-1234%27");
	}
}
