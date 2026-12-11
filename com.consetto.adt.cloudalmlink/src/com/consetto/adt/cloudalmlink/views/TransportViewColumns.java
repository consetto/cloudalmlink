package com.consetto.adt.cloudalmlink.views;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import com.consetto.adt.cloudalmlink.core.CalmProblem;
import com.consetto.adt.cloudalmlink.model.FeatureElement;
import com.consetto.adt.cloudalmlink.model.VersionElement;

/**
 * Factory providing column definitions for the Transport View table.
 * Centralizes column configuration that was previously scattered in createColumns().
 */
public final class TransportViewColumns {

	private TransportViewColumns() {
		// Prevent instantiation
	}

	/**
	 * Gets the list of column definitions for the transport view.
	 *
	 * @return Immutable list of column definitions
	 */
	public static List<TableColumnDefinition<VersionElement>> getColumns() {
		return List.of(
				new TableColumnDefinition<>(
						"ID",
						80,
						VersionElement::getID,
						Comparator.comparing(VersionElement::getID, Comparator.nullsLast(Comparator.naturalOrder()))
				),
				new TableColumnDefinition<>(
						"Transport",
						120,
						VersionElement::getTransportId,
						Comparator.comparing(VersionElement::getTransportId, Comparator.nullsLast(Comparator.naturalOrder()))
				),
				new TableColumnDefinition<>(
						"TR Owner",
						100,
						v -> v.getAuthor() != null ? v.getAuthor() : "",
						Comparator.comparing(VersionElement::getAuthor, Comparator.nullsLast(Comparator.naturalOrder()))
				),
				new TableColumnDefinition<>(
						"Title",
						180,
						VersionElement::getTitle,
						Comparator.comparing(VersionElement::getTitle, Comparator.nullsLast(Comparator.naturalOrder()))
				),
				new TableColumnDefinition<>(
						"Feature",
						100,
						TransportViewColumns::featureIdText,
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getDisplayId() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Feature Title",
						200,
						TransportViewColumns::featureTitleText,
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getTitle() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Status",
						150,
						v -> featureText(v, FeatureElement::getStatus),
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getStatus() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Responsible",
						100,
						v -> featureText(v, FeatureElement::getResponsibleId),
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getResponsibleId() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Workstream",
						120,
						v -> featureText(v, FeatureElement::getWorkstreamName),
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getWorkstreamName() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Priority",
						100,
						v -> featureText(v, FeatureElement::getPriority),
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getPriority() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Modified",
						100,
						v -> featureText(v, FeatureElement::getModifiedDate),
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getModifiedDate() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Scope",
						120,
						v -> featureText(v, FeatureElement::getScopeName),
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getScopeName() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Release",
						120,
						v -> featureText(v, FeatureElement::getReleaseName),
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getReleaseName() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				),
				new TableColumnDefinition<>(
						"Requirement",
						200,
						v -> featureText(v, FeatureElement::getRequirementTitle),
						Comparator.comparing(
								v -> v.getFeature() != null ? v.getFeature().getRequirementTitle() : "",
								Comparator.nullsLast(Comparator.naturalOrder())
						)
				)
		);
	}

	/** Text of a feature column: the feature's value, empty if the lookup failed, else "No Feature". */
	private static String featureText(VersionElement v, Function<FeatureElement, String> value) {
		if (v.getFeature() != null) {
			return value.apply(v.getFeature());
		}
		return v.getFeatureProblem() != null ? "" : "No Feature";
	}

	/** Feature column: says that the lookup failed. */
	private static String featureIdText(VersionElement v) {
		if (v.getFeature() == null && v.getFeatureProblem() != null) {
			return CalmProblem.NOT_RETRIEVED;
		}
		return featureText(v, FeatureElement::getDisplayId);
	}

	/** Feature Title column: says what to check if the lookup failed. */
	private static String featureTitleText(VersionElement v) {
		if (v.getFeature() == null && v.getFeatureProblem() != null) {
			return v.getFeatureProblem().message();
		}
		return featureText(v, FeatureElement::getTitle);
	}
}
