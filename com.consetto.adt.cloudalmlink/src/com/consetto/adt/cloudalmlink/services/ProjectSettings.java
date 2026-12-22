package com.consetto.adt.cloudalmlink.services;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ProjectScope;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.osgi.service.prefs.BackingStoreException;

import com.consetto.adt.cloudalmlink.CloudAlmLinkConstants;
import com.consetto.adt.cloudalmlink.core.ProjectConnection;

/**
 * Reads and writes the Cloud ALM connection of an ABAP project in the project's preferences (its
 * .settings folder). The client secret is not part of them; it is only ever in {@link SecretStore}.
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
	 * Saves the connection of a project. A project that never had one is left untouched.
	 *
	 * @param project    The open project
	 * @param connection The connection
	 * @throws BackingStoreException If the project's preferences cannot be written
	 */
	public static void write(IProject project, ProjectConnection connection) throws BackingStoreException {
		ProjectConnection saved = read(project);
		if (connection.equals(saved) || !connection.enabled() && saved.equals(ProjectConnection.NONE)) {
			return;
		}
		IEclipsePreferences node = node(project);
		node.putBoolean(ENABLED, connection.enabled());
		node.put(TENANT, connection.tenant());
		node.put(REGION, connection.region());
		node.put(CLIENT_ID, connection.clientId());
		node.flush();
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
