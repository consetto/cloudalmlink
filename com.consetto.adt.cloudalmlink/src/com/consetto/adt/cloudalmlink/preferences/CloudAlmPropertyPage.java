package com.consetto.adt.cloudalmlink.preferences;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.Adapters;
import org.eclipse.equinox.security.storage.StorageException;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.dialogs.PreferencesUtil;
import org.eclipse.ui.dialogs.PropertyPage;
import org.osgi.service.prefs.BackingStoreException;

import com.consetto.adt.cloudalmlink.core.ProjectConnection;
import com.consetto.adt.cloudalmlink.core.SecretInput;
import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.services.PreferenceService;
import com.consetto.adt.cloudalmlink.services.ProjectSettings;
import com.consetto.adt.cloudalmlink.services.SecretStore;
import com.consetto.adt.cloudalmlink.util.CloudAlmLinkLogger;

/**
 * Project properties page for an ABAP project's own Cloud ALM connection. While it is switched off
 * the page shows the workspace settings, which then apply to the project.
 */
public class CloudAlmPropertyPage extends PropertyPage {

	/** The page id in plugin.xml */
	static final String ID = "com.consetto.adt.cloudalmlink.preferences.CloudAlmPropertyPage";

	/** Page data that hides the link to the other settings page, because that one opened this page. */
	static final Object NO_LINK = new Object();

	private Button enabledButton;
	private Text tenantText;
	private Text regionText;
	private Text clientIdText;
	private Text secretText;
	private Label hint;
	private Link workspaceLink;
	private boolean linkHidden;

	/** The project's own values; kept while the workspace settings are shown instead. */
	private ProjectConnection own;
	private SecretInput secret;
	/** True while the page itself fills the fields. */
	private boolean filling;

	@Override
	protected Control createContents(Composite parent) {
		Composite page = new Composite(parent, SWT.NONE);
		GridLayoutFactory.fillDefaults().numColumns(2).applyTo(page);

		enabledButton = new Button(page, SWT.CHECK);
		enabledButton.setText("Enable project specific settings");
		enabledButton.addSelectionListener(SelectionListener.widgetSelectedAdapter(e -> switchSettings()));
		workspaceLink = new Link(page, SWT.NONE);
		workspaceLink.setText("<a>Configure Workspace Settings...</a>");
		GridDataFactory.fillDefaults().align(SWT.END, SWT.CENTER).grab(true, false).applyTo(workspaceLink);
		workspaceLink.addSelectionListener(SelectionListener.widgetSelectedAdapter(e -> openWorkspaceSettings()));

		workspaceLink.setVisible(!linkHidden);

		tenantText = createField(page, "Tenant:", SWT.NONE);
		regionText = createField(page, "Region:", SWT.NONE);
		clientIdText = createField(page, "Client ID:", SWT.NONE);
		// Do not show the secret on screen (screen sharing, screenshots)
		secretText = createField(page, "Client Secret:", SWT.PASSWORD);

		hint = new Label(page, SWT.WRAP);
		GridDataFactory.fillDefaults().span(2, 1).grab(true, false).hint(300, SWT.DEFAULT).indent(0, 5).applyTo(hint);

		own = ProjectSettings.read(getProject());
		secret = SecretInput.stored(own.account(), own.enabled() ? storedSecret(own) : "");
		enabledButton.setSelection(own.enabled());
		showSettings();
		return page;
	}

	@Override
	public void applyData(Object data) {
		super.applyData(data);
		if (data == NO_LINK) {
			linkHidden = true;
			if (workspaceLink != null) {
				workspaceLink.setVisible(false);
			}
		}
	}

	private Text createField(Composite page, String label, int style) {
		new Label(page, SWT.NONE).setText(label);
		Text text = new Text(page, SWT.BORDER | SWT.SINGLE | style);
		GridDataFactory.fillDefaults().grab(true, false).applyTo(text);
		text.addModifyListener(e -> fieldChanged(text));
		return text;
	}

	@Override
	protected void contributeButtons(Composite parent) {
		((GridLayout) parent.getLayout()).numColumns++;
		Button testButton = new Button(parent, SWT.PUSH);
		testButton.setText("Test Connection");
		setButtonLayoutData(testButton);
		testButton.addSelectionListener(SelectionListener.widgetSelectedAdapter(e -> testConnection()));
	}

	private void switchSettings() {
		boolean enabled = enabledButton.getSelection();
		if (enabled && own.tenant().isEmpty() && own.region().isEmpty() && own.clientId().isEmpty()) {
			// Nothing entered yet: start from the workspace settings that applied until now
			CloudAlmConfig workspace = PreferenceService.getInstance().getCloudAlmConfig();
			own = new ProjectConnection(true, workspace.tenant(), workspace.region(), workspace.clientId());
			String stored = storedSecret(own);
			// The workspace may still use a plain-text secret that Secure Storage could not take over
			secret = workspace.clientSecret().isEmpty() || workspace.clientSecret().equals(stored) || !own.hasAccount()
					? SecretInput.stored(own.account(), stored)
					: SecretInput.unsaved(own.account(), workspace.clientSecret());
		} else {
			own = new ProjectConnection(enabled, own.tenant(), own.region(), own.clientId());
			if (enabled && !secret.needsSaving()) {
				secret = SecretInput.stored(own.account(), storedSecret(own));
			}
		}
		showSettings();
	}

	/** Shows the project's settings if they are switched on, otherwise the workspace's. */
	private void showSettings() {
		boolean enabled = own.enabled();
		CloudAlmConfig workspace = enabled ? null : PreferenceService.getInstance().getCloudAlmConfig();
		filling = true;
		try {
			tenantText.setText(enabled ? own.tenant() : workspace.tenant());
			regionText.setText(enabled ? own.region() : workspace.region());
			clientIdText.setText(enabled ? own.clientId() : workspace.clientId());
			secretText.setText(enabled ? secret.text() : workspace.clientSecret());
		} finally {
			filling = false;
		}
		for (Text text : new Text[] { tenantText, regionText, clientIdText, secretText }) {
			text.setEnabled(enabled);
		}
		hint.setText(enabled
				? "The client secret is kept in Eclipse Secure Storage on this computer, not in the project."
				: "This project uses the workspace settings.");
		hint.getParent().layout();
		validate();
	}

	private void fieldChanged(Text source) {
		if (filling) {
			return;
		}
		if (source == secretText) {
			secret = secret.typed(secretText.getText());
		} else {
			own = new ProjectConnection(true, tenantText.getText(), regionText.getText(), clientIdText.getText());
			secret = secret.forAccount(own.account());
			if (!secretText.getText().equals(secret.text())) {
				filling = true;
				try {
					secretText.setText(secret.text());
				} finally {
					filling = false;
				}
			}
		}
		validate();
	}

	/** Refuses only what can never work; missing values may still be entered later. */
	private void validate() {
		String error = null;
		if (own.enabled()) {
			if (!own.tenant().isEmpty() && !CloudAlmConfig.isHostLabel(own.tenant())) {
				error = "Tenant may only contain letters, digits and hyphens";
			} else if (!own.region().isEmpty() && !CloudAlmConfig.isHostLabel(own.region())) {
				error = "Region may only contain letters, digits and hyphens";
			} else if (secret.isTyped() && !secret.text().isEmpty() && !own.hasAccount()) {
				error = "Enter tenant, region and client ID as well; the client secret is saved for them";
			}
		}
		setErrorMessage(error);
		setValid(error == null);
	}

	private void testConnection() {
		CloudAlmConfig config;
		if (own.enabled()) {
			// An empty field for a changed account means: use the secret that is stored for it, if any
			String value = secret.isUnknown() ? storedSecret(own) : secret.text();
			config = new CloudAlmConfig(own.tenant(), own.region(), own.clientId(), value);
		} else {
			config = PreferenceService.getInstance().getCloudAlmConfig();
		}
		ConnectionTest.run(getShell(), config);
	}

	private void openWorkspaceSettings() {
		PreferencesUtil.createPreferenceDialogOn(getShell(), CloudAlmPeferencePage.ID,
				new String[] { CloudAlmPeferencePage.ID }, NO_LINK).open();
		if (!own.enabled() && !tenantText.isDisposed()) {
			showSettings();
		}
	}

	/** Back to the workspace settings. The project's own values are kept for switching on again. */
	@Override
	protected void performDefaults() {
		enabledButton.setSelection(false);
		switchSettings();
		super.performDefaults();
	}

	@Override
	public boolean performOk() {
		if (enabledButton == null) {
			return true; // The page was never shown
		}
		boolean saveSecret = own.enabled() && own.hasAccount() && secret.needsSaving();
		if (saveSecret && secret.text().isEmpty() && !storedSecret(own).isEmpty() && !confirmRemoval()) {
			return false;
		}
		try {
			// First the secret: if it cannot be stored, the page stays open with what the user typed
			if (saveSecret) {
				SecretStore.write(own.account(), secret.text());
			}
			ProjectSettings.write(getProject(), own);
		} catch (StorageException | IOException e) {
			CloudAlmLinkLogger.logWarning("Cannot save the client secret to Secure Storage: " + e.getMessage());
			MessageDialog.openError(getShell(), "Cloud ALM Link",
					"The client secret could not be saved to Eclipse Secure Storage (" + e.getMessage()
							+ "). The project settings were not changed.");
			return false;
		} catch (BackingStoreException e) {
			CloudAlmLinkLogger.logError("Cannot save the Cloud ALM settings of the project", e);
			MessageDialog.openError(getShell(), "Cloud ALM Link",
					"The project settings could not be saved: " + e.getMessage());
			return false;
		}
		if (own.enabled()) {
			secret = SecretInput.stored(own.account(), storedSecret(own));
			showSettings();
		}
		return true;
	}

	/** Asks before removing a secret that the workspace or another project uses as well. */
	private boolean confirmRemoval() {
		List<String> users = new ArrayList<>();
		PreferenceService workspace = PreferenceService.getInstance();
		if (own.account().equals(CloudAlmConfig.secretAccount(workspace.getTenant(), workspace.getRegion(),
				workspace.getClientId()))) {
			users.add("the workspace settings");
		}
		for (IProject project : ProjectSettings.findUsing(own.account())) {
			if (!project.equals(getProject())) {
				users.add("project " + project.getName());
			}
		}
		return users.isEmpty() || MessageDialog.openConfirm(getShell(), "Cloud ALM Link",
				"The same tenant, region and client ID are also used by " + String.join(", ", users)
						+ ". Removing the client secret removes it there as well.\n\nRemove it?");
	}

	private IProject getProject() {
		return Adapters.adapt(getElement(), IProject.class);
	}

	private static String storedSecret(ProjectConnection connection) {
		return connection.resolve(() -> null, PreferenceService::readStoredSecret).clientSecret();
	}
}
