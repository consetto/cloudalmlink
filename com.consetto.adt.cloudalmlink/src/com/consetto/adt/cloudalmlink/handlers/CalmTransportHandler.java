package com.consetto.adt.cloudalmlink.handlers;

import java.net.MalformedURLException;
import java.net.URL;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.ITreeSelection;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;

import com.consetto.adt.cloudalmlink.core.AdtResponseParser;
import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.model.FeatureElement;
import com.consetto.adt.cloudalmlink.services.ICloudAlmApiService;
import com.consetto.adt.cloudalmlink.util.CloudAlmLinkLogger;
import com.sap.adt.tm.impl.Request;

/**
 * Command handler for opening a transport request's associated feature in Cloud ALM.
 * Fetches the feature via Cloud ALM API or falls back to description parsing.
 */
public class CalmTransportHandler extends AbstractHandler {

	private ICloudAlmApiService apiService;

	@Override
	public Object execute(ExecutionEvent event) throws ExecutionException {
		IWorkbenchWindow window = HandlerUtil.getActiveWorkbenchWindowChecked(event);
		ITreeSelection selection = (ITreeSelection) window.getSelectionService().getSelection();

		if (selection.size() == 1) {
			Object selObject = selection.getFirstElement();
			// A fresh handler per run picks up changed settings and retries after a failed login
			closeApiService();

			if (selObject instanceof Request req) {
				IProject project = ProjectResolver.ofRequest(req, selection, HandlerUtil.getActivePart(event));
				CloudAlmConfig config = ProjectResolver.configToOpen(project, window.getShell());
				if (config == null) {
					return null;
				}
				apiService = new CalmApiHandler(config);

				String transportId = req.getNumber();
				String featureId = getFeatureFromApi(transportId);

				// Fall back to description parsing if API lookup fails
				if (featureId == null) {
					featureId = AdtResponseParser.extractFeatureIdFromDescription(req.getDesc());
				}

				if (featureId != null) {
					// Use centralized URL building from CloudAlmConfig
					String calmURL = config.featureUrl(featureId);
					try {
						PlatformUI.getWorkbench().getBrowserSupport().getExternalBrowser().openURL(new URL(calmURL));
					} catch (PartInitException | MalformedURLException e) {
						CloudAlmLinkLogger.logError("Failed to open browser for URL: " + calmURL, e);
						MessageDialog.openError(window.getShell(), "Cloud ALM Link",
								"Could not open browser. Please check the Error Log for details.");
					}
				} else if (!apiService.isConfigured()) {
					// Cloud ALM was not asked, so "no feature" would be wrong
					MessageDialog.openWarning(window.getShell(), "Cloud ALM Link",
							"The feature of transport " + transportId + " could not be retrieved. "
									+ ProjectResolver.incompleteSettings(project, "client ID and client secret"));
				} else if (apiService.getProblem() != null) {
					MessageDialog.openWarning(window.getShell(), "Cloud ALM Link",
							"The feature of transport " + transportId + " could not be retrieved: "
									+ apiService.getProblem().message() + ".");
				} else {
					MessageDialog.openInformation(window.getShell(), "Cloud ALM Link",
							"No feature found for transport " + transportId);
				}
			}
		}

		return null;
	}

	/**
	 * Fetches the Cloud ALM feature ID via API for the given transport.
	 *
	 * @param transportId The transport request ID (e.g., "A4HK900020")
	 * @return The feature displayId if found, null otherwise
	 */
	private String getFeatureFromApi(String transportId) {
		if (transportId == null || transportId.isEmpty()) {
			return null;
		}

		FeatureElement feature = apiService.getFeature(transportId);
		if (feature != null) {
			return feature.getDisplayId();
		}
		return null;
	}

	private void closeApiService() {
		if (apiService != null) {
			apiService.close();
			apiService = null;
		}
	}

	@Override
	public void dispose() {
		closeApiService();
		super.dispose();
	}
}
