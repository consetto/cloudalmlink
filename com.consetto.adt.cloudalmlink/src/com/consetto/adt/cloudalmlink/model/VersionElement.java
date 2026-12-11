package com.consetto.adt.cloudalmlink.model;

import com.consetto.adt.cloudalmlink.core.CalmProblem;

/**
 * Represents a single version/transport entry from ADT.
 * Contains version metadata and an optional associated Cloud ALM feature.
 */
public class VersionElement {

	private String versionId;
	private String title;
	private String updated;
	private String transportId;
	private String author;
	private FeatureElement feature;
	private CalmProblem featureProblem;

	public void setID(String versionId) {
		this.versionId = versionId;
	}

	public void setTransport(String transportId) {
		this.transportId = transportId;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public void setLastUpdate(String lastUpdate) {
		this.updated = lastUpdate;
	}

	public void setAuthor(String author) {
		this.author = author;
	}

	public String getTransportId() {
		return transportId;
	}

	public void setFeature(FeatureElement feature) {
		this.feature = feature;
	}

	public String getTitle() {
		return title;
	}

	public String getAuthor() {
		return author;
	}

	public FeatureElement getFeature() {
		return feature;
	}

	/**
	 * @param featureProblem Why the feature could not be looked up, or null
	 */
	public void setFeatureProblem(CalmProblem featureProblem) {
		this.featureProblem = featureProblem;
	}

	/**
	 * @return Why the feature could not be looked up, or null if it was looked up (or has none)
	 */
	public CalmProblem getFeatureProblem() {
		return featureProblem;
	}

	public String getID() {
		return versionId;
	}

	public String getLastUpdate() {
		return updated;
	}
}
