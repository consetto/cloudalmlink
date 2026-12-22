package com.consetto.adt.cloudalmlink.preferences;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;

import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.services.PreferenceService;
import com.consetto.adt.cloudalmlink.services.ProjectSettings;

/**
 * Asks before a client secret is removed that other settings use as well. Secrets are stored once
 * per tenant, region and client ID, so removing one affects all settings with these values.
 */
final class SecretRemoval {

	private SecretRemoval() {
	}

	/**
	 * Asks the user if the secret is used elsewhere. Only open projects can be checked.
	 *
	 * @param shell   The parent of the question
	 * @param account The account of the secret, see {@link CloudAlmConfig#secretAccount}
	 * @param project The project whose settings are edited, or null for the workspace settings
	 * @return true if the secret may be removed
	 */
	static boolean confirm(Shell shell, String account, IProject project) {
		List<String> users = new ArrayList<>();
		PreferenceService workspace = PreferenceService.getInstance();
		if (project != null && account.equals(CloudAlmConfig.secretAccount(workspace.getTenant(),
				workspace.getRegion(), workspace.getClientId()))) {
			users.add("the workspace settings");
		}
		for (IProject other : ProjectSettings.findUsing(account)) {
			if (!other.equals(project)) {
				users.add("project " + other.getName());
			}
		}
		return users.isEmpty() || MessageDialog.openConfirm(shell, "Cloud ALM Link",
				"The same tenant, region and client ID are also used by " + String.join(", ", users)
						+ ". Removing the client secret removes it there as well.\n\nRemove it?");
	}
}
