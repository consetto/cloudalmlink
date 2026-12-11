package com.consetto.adt.cloudalmlink.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Unit tests for {@link CalmProblem}: which HTTP answers mean "no feature" and which mean the
 * lookup failed.
 */
@DisplayName("CalmProblem")
class CalmProblemTest {

	@ParameterizedTest(name = "token status {0} -> {1}")
	@CsvSource(nullValues = "none", value = {
			"200, none",
			"400, CREDENTIALS",
			"401, CREDENTIALS",
			"403, CREDENTIALS",
			"500, ERROR",
			"503, ERROR" })
	@DisplayName("should classify token endpoint answers")
	void shouldClassifyTokenStatus(int status, CalmProblem expected) {
		assertThat(CalmProblem.ofTokenStatus(status)).isEqualTo(expected);
	}

	@ParameterizedTest(name = "feature status {0} -> {1}")
	@CsvSource(nullValues = "none", value = {
			"200, none",
			"204, none",
			"404, none",
			"401, CREDENTIALS",
			"403, CREDENTIALS",
			"400, ERROR",
			"500, ERROR" })
	@DisplayName("should classify Features API answers")
	void shouldClassifyFeatureStatus(int status, CalmProblem expected) {
		assertThat(CalmProblem.ofFeatureStatus(status)).isEqualTo(expected);
	}
}
