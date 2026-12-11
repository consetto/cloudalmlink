package com.consetto.adt.cloudalmlink.preferences;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.equinox.security.storage.StorageException;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.preference.BooleanFieldEditor;
import org.eclipse.jface.preference.FieldEditorPreferencePage;
import org.eclipse.jface.preference.StringFieldEditor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;

import com.consetto.adt.cloudalmlink.handlers.CalmApiHandler;
import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.services.PreferenceService;
import com.consetto.adt.cloudalmlink.util.CloudAlmLinkLogger;

/**
 * Preference page for configuring Cloud ALM connection settings.
 * Allows users to enter tenant, region, and OAuth client credentials.
 */
public class CloudAlmPeferencePage extends FieldEditorPreferencePage implements IWorkbenchPreferencePage {

	private StringFieldEditor tenantEditor;
	private StringFieldEditor regionEditor;
	private StringFieldEditor clientIdEditor;
	private StringFieldEditor secretEditor;

	public CloudAlmPeferencePage() {
		super(GRID);
		setPreferenceStore(PreferenceService.getInstance().getPreferenceStore());
		setDescription("Please enter tenant and region from Cloud ALM: https://tenant.region.alm.cloud.sap");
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
		String[] failure = new String[1];
		try {
			new ProgressMonitorDialog(getShell()).run(true, false, monitor -> {
				monitor.beginTask("Connecting to Cloud ALM...", IProgressMonitor.UNKNOWN);
				try (CalmApiHandler handler = new CalmApiHandler(config)) {
					failure[0] = handler.testConnection();
				}
				monitor.done();
			});
		} catch (InvocationTargetException e) {
			CloudAlmLinkLogger.logError("Cloud ALM connection test failed", e.getCause());
			failure[0] = "The test failed: " + e.getCause();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return;
		}
		if (failure[0] == null) {
			MessageDialog.openInformation(getShell(), "Cloud ALM Link", "Connected to " + config.baseUrl()
					+ ".\n\nClient ID and client secret are valid, and the Features API answers.");
		} else {
			MessageDialog.openWarning(getShell(), "Cloud ALM Link", failure[0]);
		}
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
