package com.consetto.adt.cloudalmlink.handlers;

import java.net.URL;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.hyperlink.IHyperlink;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;

import com.consetto.adt.cloudalmlink.core.CalmProblem;
import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.model.CloudAlmItemType;
import com.consetto.adt.cloudalmlink.services.ICloudAlmApiService;
import com.consetto.adt.cloudalmlink.util.CloudAlmLinkLogger;

/**
 * Represents a Cloud ALM reference found in source code comments.
 * Supports features (6-NNNN), tasks/requirements (3-NNNN), documents (7-NNNN), and libraries (15-NNNN).
 * Opens the corresponding page in the Cloud ALM tenant of the source's ABAP project when clicked.
 */
public class CalmComment implements IHyperlink {

	private static final String TITLE = "Cloud ALM Link";

	private final IRegion region;
	private final String itemId;
	private final ITextViewer viewer;

	public CalmComment(IRegion region, String itemId, ITextViewer viewer) {
		this.region = region;
		this.itemId = itemId;
		this.viewer = viewer;
	}

	@Override
	public IRegion getHyperlinkRegion() {
		return region;
	}

	@Override
	public String getTypeLabel() {
		return "Open in Cloud ALM";
	}

	@Override
	public String getHyperlinkText() {
		return "Open " + itemId + " in Cloud ALM";
	}

	@Override
	public void open() {
		Shell shell = viewer.getTextWidget().getShell();
		IProject project = ProjectResolver.ofViewer(viewer);
		CloudAlmConfig config = ProjectResolver.configToOpen(project, shell);
		if (config == null) {
			return;
		}
		if (CloudAlmItemType.fromId(itemId) == CloudAlmItemType.DOCUMENT) {
			openDocument(config, project, shell);
			return;
		}
		String url = CloudAlmItemType.getUrlForItem(itemId, config);
		if (url == null) {
			CloudAlmLinkLogger.logWarning("Cannot open " + itemId + ": unknown kind of Cloud ALM item");
			return;
		}
		openBrowser(url);
	}

	/** Looks up the UUID of the document in the background, then opens its page. */
	private void openDocument(CloudAlmConfig config, IProject project, Shell shell) {
		if (!config.isValid()) {
			MessageDialog.openWarning(shell, TITLE, "Opening document " + itemId + " needs access to the Cloud ALM API. "
					+ ProjectResolver.incompleteSettings(project, "client ID and client secret"));
			return;
		}
		Display display = shell.getDisplay();
		Job job = Job.create("Looking up Cloud ALM document " + itemId, monitor -> {
			String uuid;
			CalmProblem problem;
			try (ICloudAlmApiService apiService = new CalmApiHandler(config)) {
				uuid = apiService.getDocumentUuid(itemId);
				problem = apiService.getProblem();
			}
			if (monitor.isCanceled()) {
				return Status.CANCEL_STATUS;
			}
			if (!display.isDisposed()) {
				display.asyncExec(() -> showDocument(config, uuid, problem, shell));
			}
			return Status.OK_STATUS;
		});
		job.setUser(true);
		job.schedule();
	}

	private void showDocument(CloudAlmConfig config, String uuid, CalmProblem problem, Shell shell) {
		if (uuid != null) {
			openBrowser(config.documentUrl(uuid));
			return;
		}
		// The editor's window may have been closed during the lookup
		Shell parent = shell.isDisposed() ? null : shell;
		if (problem == null) {
			MessageDialog.openInformation(parent, TITLE, "No Cloud ALM document found for " + itemId + ".");
		} else {
			String hint = problem == CalmProblem.CREDENTIALS
					? " The service key also needs the scope calm-api.documents.read."
					: "";
			MessageDialog.openWarning(parent, TITLE,
					"Document " + itemId + " could not be looked up: " + problem.message() + "." + hint);
		}
	}

	private static void openBrowser(String url) {
		try {
			PlatformUI.getWorkbench().getBrowserSupport().getExternalBrowser().openURL(new URL(url));
		} catch (Exception e) {
			CloudAlmLinkLogger.logError("Failed to open browser for URL: " + url, e);
		}
	}
}
