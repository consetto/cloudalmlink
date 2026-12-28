package com.consetto.adt.cloudalmlink.preferences;

import java.io.IOException;
import java.util.Arrays;

import org.eclipse.core.resources.IProject;
import org.eclipse.equinox.security.storage.StorageException;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.preference.BooleanFieldEditor;
import org.eclipse.jface.preference.FieldEditorPreferencePage;
import org.eclipse.jface.preference.StringFieldEditor;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.dialogs.ElementListSelectionDialog;
import org.eclipse.ui.dialogs.PreferencesUtil;
import org.eclipse.ui.model.WorkbenchLabelProvider;

import com.consetto.adt.cloudalmlink.core.SecretInput;
import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.services.PreferenceService;
import com.consetto.adt.cloudalmlink.util.CloudAlmLinkLogger;
import com.sap.adt.project.AdtCoreProjectServiceFactory;
import com.sap.adt.project.IAdtCoreProject;
import com.sap.adt.project.IAdtCoreProjectService;

/**
 * Preference page for configuring Cloud ALM connection settings.
 * Allows users to enter tenant, region, and OAuth client credentials.
 */
public class CloudAlmPeferencePage extends FieldEditorPreferencePage implements IWorkbenchPreferencePage {

	/** The page id in plugin.xml */
	static final String ID = "com.consetto.adt.cloudalmlink.preferences.CloudAlmPeferencePage";

	private Link projectLink;
	private boolean linkHidden;
	private StringFieldEditor tenantEditor;
	private StringFieldEditor regionEditor;
	private StringFieldEditor clientIdEditor;
	private SecretFieldEditor secretEditor;

	public CloudAlmPeferencePage() {
		super(GRID);
		setPreferenceStore(PreferenceService.getInstance().getPreferenceStore());
		setDescription("Used by all ABAP projects without their own settings.\n"
				+ "Please enter tenant and region from Cloud ALM: https://tenant.region.alm.cloud.sap");
	}

	@Override
	protected Control createContents(Composite parent) {
		Composite page = new Composite(parent, SWT.NONE);
		GridLayoutFactory.fillDefaults().applyTo(page);
		projectLink = new Link(page, SWT.NONE);
		projectLink.setText("<a>Configure Project Settings...</a>");
		GridDataFactory.fillDefaults().align(SWT.END, SWT.CENTER).applyTo(projectLink);
		projectLink.addSelectionListener(SelectionListener.widgetSelectedAdapter(e -> openProjectSettings()));
		projectLink.setVisible(!linkHidden);
		GridDataFactory.fillDefaults().grab(true, true).applyTo(super.createContents(page));
		return page;
	}

	@Override
	public void applyData(Object data) {
		super.applyData(data);
		if (data == CloudAlmPropertyPage.NO_LINK) {
			linkHidden = true;
			if (projectLink != null) {
				projectLink.setVisible(false);
			}
		}
	}

	/** Lets the user choose an ABAP project and opens its Cloud ALM settings. */
	private void openProjectSettings() {
		ElementListSelectionDialog dialog = new ElementListSelectionDialog(getShell(), new WorkbenchLabelProvider());
		dialog.setTitle("Configure Project Settings");
		dialog.setMessage("Select the ABAP project to configure:");
		dialog.setEmptyListMessage("There are no open ABAP projects in this workspace.");
		IAdtCoreProjectService projects = AdtCoreProjectServiceFactory.createCoreProjectService();
		dialog.setElements(Arrays.stream(projects.getAvailableAdtCoreProjects())
				.filter(project -> projects.isAdtProjectWithNature(project, IAdtCoreProject.ABAP_PROJECT_NATURE))
				.toArray());
		if (dialog.open() == Window.OK && dialog.getFirstResult() instanceof IProject project) {
			PreferencesUtil.createPropertyDialogOn(getShell(), project, CloudAlmPropertyPage.ID,
					new String[] { CloudAlmPropertyPage.ID }, CloudAlmPropertyPage.NO_LINK).open();
		}
	}

	@Override
	public void createFieldEditors() {
		tenantEditor = new HostLabelFieldEditor(PreferenceConstants.P_TEN, "Tenant:", getFieldEditorParent());
		addField(tenantEditor);
		regionEditor = new HostLabelFieldEditor(PreferenceConstants.P_REG, "Region:", getFieldEditorParent());
		addField(regionEditor);
		clientIdEditor = new StringFieldEditor(PreferenceConstants.P_CID, "Client ID:", getFieldEditorParent());
		addField(clientIdEditor);
		secretEditor = new SecretFieldEditor(PreferenceConstants.P_KEY, "Client Secret:", getFieldEditorParent());
		// Do not show the secret on screen (screen sharing, screenshots)
		secretEditor.getTextControl(getFieldEditorParent()).setEchoChar('*');
		addField(secretEditor);
		for (StringFieldEditor editor : new StringFieldEditor[] { tenantEditor, regionEditor, clientIdEditor }) {
			editor.getTextControl(getFieldEditorParent()).addModifyListener(e -> secretEditor.accountChanged());
		}
		addField(new BooleanFieldEditor(PreferenceConstants.P_DEMO, "Enable Demo Mode", getFieldEditorParent()));
	}

	@Override
	public void init(IWorkbench workbench) {
		// No initialization required
	}

	@Override
	protected void contributeButtons(Composite parent) {
		((GridLayout) parent.getLayout()).numColumns++;
		Button testButton = new Button(parent, SWT.PUSH);
		testButton.setText("Test Connection");
		setButtonLayoutData(testButton);
		testButton.addSelectionListener(SelectionListener.widgetSelectedAdapter(e -> testConnection()));
	}

	/**
	 * Tests the values as they are on the page, before they are applied.
	 */
	private void testConnection() {
		CloudAlmConfig config = new CloudAlmConfig(tenantEditor.getStringValue(), regionEditor.getStringValue(),
				clientIdEditor.getStringValue(), secretEditor.secretToTest());
		ConnectionTest.run(getShell(), config);
	}

	/** The account the values on the page belong to. */
	private String account() {
		return CloudAlmConfig.secretAccount(tenantEditor.getStringValue(), regionEditor.getStringValue(),
				clientIdEditor.getStringValue());
	}

	@Override
	public boolean performOk() {
		if (secretEditor == null) {
			return super.performOk(); // The page was never shown
		}
		if (!secretEditor.confirmRemoval()) {
			return false;
		}
		secretEditor.discardPlainSecretOfOldAccount();
		boolean saved = super.performOk();
		if (saved) {
			secretEditor.reloadIfChanged();
		}
		return saved;
	}

	/**
	 * Edits the client secret in Eclipse Secure Storage instead of the plain-text preference store.
	 * The secret is only written if the user edited it, and never moves on to another account.
	 */
	private class SecretFieldEditor extends StringFieldEditor {

		private SecretInput secret = SecretInput.stored("", "");
		/** True while the page itself fills the field. */
		private boolean filling;

		SecretFieldEditor(String name, String labelText, Composite parent) {
			super(name, labelText, parent);
			getTextControl().addModifyListener(e -> {
				if (!filling) {
					secret = secret.typed(getTextControl().getText());
				}
			});
		}

		/** Runs after the other fields are loaded, so the account is the saved one. */
		@Override
		protected void doLoad() {
			secret = SecretInput.stored(account(), PreferenceService.getInstance().getClientSecret());
			showSecret();
		}

		/** The defaults have no account, so no secret either; the stored one is left alone. */
		@Override
		protected void doLoadDefault() {
			accountChanged();
			valueChanged();
		}

		void accountChanged() {
			secret = secret.forAccount(account());
			showSecret();
		}

		private void showSecret() {
			Text text = getTextControl();
			if (text == null || text.getText().equals(secret.text())) {
				return;
			}
			filling = true;
			try {
				text.setText(secret.text());
			} finally {
				filling = false;
			}
		}

		/** An empty field for a changed account means: use the secret that is stored for it, if any. */
		String secretToTest() {
			return secret.isUnknown() ? PreferenceService.readStoredSecret(account()) : secret.text();
		}

		boolean confirmRemoval() {
			return !secret.needsSaving() || !secret.text().isEmpty()
					|| PreferenceService.readStoredSecret(account()).isEmpty()
					|| SecretRemoval.confirm(getShell(), account(), null);
		}

		/**
		 * A plain-text secret that Secure Storage could not take over belongs to the account saved so
		 * far. It would move to the new account if it were still there once that one is saved.
		 */
		void discardPlainSecretOfOldAccount() {
			if (secret.isUnknown()) {
				getPreferenceStore().setToDefault(getPreferenceName());
			}
		}

		void reloadIfChanged() {
			if (secret.needsSaving() || secret.isUnknown()) {
				load();
			}
		}

		/** Writes Secure Storage; the default handling would only reset the plain preference. */
		@Override
		public void store() {
			if (secret.needsSaving()) {
				doStore();
			}
		}

		@Override
		protected void doStore() {
			try {
				PreferenceService.getInstance().setClientSecret(getStringValue());
			} catch (StorageException | IOException e) {
				// Do not lose what the user typed: keep it in the preferences as older versions did;
				// it moves to Secure Storage as soon as that works again
				getPreferenceStore().setValue(getPreferenceName(), getStringValue());
				CloudAlmLinkLogger.logWarning("Cannot save the client secret to Secure Storage: " + e.getMessage());
				MessageDialog.openWarning(getShell(), "Cloud ALM Link",
						"The client secret could not be saved to Eclipse Secure Storage (" + e.getMessage()
								+ "). It is kept unencrypted in the workspace preferences until Secure Storage is available.");
			}
		}
	}

	/**
	 * Accepts only what can be one label of the Cloud ALM host name (e.g. "mycompany", "eu10"),
	 * because tenant and region decide where the client credentials are sent.
	 */
	private static class HostLabelFieldEditor extends StringFieldEditor {

		HostLabelFieldEditor(String name, String labelText, Composite parent) {
			super(name, labelText, parent);
			setErrorMessage(labelText.replace(":", "") + " may only contain letters, digits and hyphens");
		}

		@Override
		protected boolean doCheckState() {
			String value = getStringValue();
			return value.isEmpty() || CloudAlmConfig.isHostLabel(value);
		}
	}
}
