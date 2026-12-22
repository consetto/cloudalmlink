package com.consetto.adt.cloudalmlink.services;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ProjectScope;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;

import com.consetto.adt.cloudalmlink.CloudAlmLinkConstants;
import com.consetto.adt.cloudalmlink.core.ProjectConnection;

/**
 * Reads the Cloud ALM connection of an ABAP project from the project's preferences (its .settings
 * folder). The client secret is not part of them; it is only ever in {@link SecretStore}.
 */
public final class ProjectSettings {

	private static final String ENABLED = "useProjectSettings";
	private static final String TENANT = "tenant";
	private static final String REGION = "region";
	private static final String CLIENT_ID = "clientId";

	private ProjectSettings() {
	}

	/**
	 * Reads the connection of a project.
	 *
	 * @param project The project, or null
	 * @return The connection; {@link ProjectConnection#NONE} without a project,
	 *         {@link ProjectConnection#UNREADABLE} if the project is closed or deleted
	 */
	public static ProjectConnection read(IProject project) {
		if (project == null) {
			return ProjectConnection.NONE;
		}
		if (!project.isAccessible()) {
			return ProjectConnection.UNREADABLE;
		}
		IEclipsePreferences node = node(project);
		return new ProjectConnection(node.getBoolean(ENABLED, false), node.get(TENANT, ""), node.get(REGION, ""),
				node.get(CLIENT_ID, ""));
	}

	/**
	 * Checks if the workspace settings may be the wrong ones for an unknown project.
	 *
	 * @return true if any open project has its own connection
	 */
	public static boolean isAnyEnabled() {
		for (IProject project : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
			if (project.isAccessible() && read(project).enabled()) {
				return true;
			}
		}
		return false;
	}

	private static IEclipsePreferences node(IProject project) {
		return new ProjectScope(project).getNode(CloudAlmLinkConstants.PLUGIN_ID);
	}
}
