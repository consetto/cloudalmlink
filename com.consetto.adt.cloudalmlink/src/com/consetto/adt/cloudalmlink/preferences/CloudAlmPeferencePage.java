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
	private StringFieldEditor secretEditor;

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
				clientIdEditor.getStringValue(), secretEditor.getStringValue());
		ConnectionTest.run(getShell(), config);
	}

	/**
	 * Edits the client secret in Eclipse Secure Storage instead of the plain-text preference store.
	 */
	private class SecretFieldEditor extends StringFieldEditor {

		SecretFieldEditor(String name, String labelText, Composite parent) {
			super(name, labelText, parent);
		}

		@Override
		protected void doLoad() {
			Text text = getTextControl();
			if (text != null) {
				text.setText(PreferenceService.getInstance().getClientSecret());
			}
		}

		@Override
		protected void doLoadDefault() {
			Text text = getTextControl();
			if (text != null) {
				text.setText("");
			}
			valueChanged();
		}

		/** Always writes Secure Storage; the default handling would only reset the plain preference. */
		@Override
		public void store() {
			doStore();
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
