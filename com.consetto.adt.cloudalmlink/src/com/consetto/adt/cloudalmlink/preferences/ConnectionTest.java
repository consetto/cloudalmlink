package com.consetto.adt.cloudalmlink.preferences;

import java.lang.reflect.InvocationTargetException;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.swt.widgets.Shell;

import com.consetto.adt.cloudalmlink.handlers.CalmApiHandler;
import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.util.CloudAlmLinkLogger;

/**
 * The Test Connection button of the workspace and the project settings.
 */
final class ConnectionTest {

	private ConnectionTest() {
	}

	/**
	 * Tests the settings with a progress dialog and tells the user the result.
	 *
	 * @param shell  The parent of the dialogs
	 * @param config The settings as they are on the page, before they are applied
	 */
	static void run(Shell shell, CloudAlmConfig config) {
		String[] failure = new String[1];
		try {
			new ProgressMonitorDialog(shell).run(true, false, monitor -> {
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
			MessageDialog.openInformation(shell, "Cloud ALM Link", "Connected to " + config.baseUrl()
					+ ".\n\nClient ID and client secret are valid, and the Features API answers.");
		} else {
			MessageDialog.openWarning(shell, "Cloud ALM Link", failure[0]);
		}
	}
}
