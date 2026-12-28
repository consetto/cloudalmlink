package com.consetto.adt.cloudalmlink.handlers;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.Adapters;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.text.ITextOperationTarget;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.ITreeSelection;
import org.eclipse.jface.viewers.TreePath;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IEditorReference;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchPart;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;

import com.consetto.adt.cloudalmlink.model.CloudAlmConfig;
import com.consetto.adt.cloudalmlink.services.PreferenceService;
import com.consetto.adt.cloudalmlink.services.ProjectSettings;
import com.sap.adt.project.ui.util.ProjectUtil;
import com.sap.adt.tm.IRequest;

/**
 * Finds the ABAP project something in the UI belongs to, and with it the Cloud ALM tenant. Never
 * falls back to an unrelated project, because that could open an item in the wrong tenant.
 */
public final class ProjectResolver {

	private static final String TITLE = "Cloud ALM Link";

	private ProjectResolver() {
	}

	/**
	 * Finds the project of a transport request.
	 *
	 * @param request    The request
	 * @param selection  The selection the request comes from
	 * @param activePart The part the request was selected in, or null
	 * @return The project, or null if it is not known
	 */
	public static IProject ofRequest(IRequest request, ISelection selection, IWorkbenchPart activePart) {
		if (request.getProject() != null) {
			return request.getProject();
		}
		// The Transport Organizer groups the requests by project
		if (selection instanceof ITreeSelection treeSelection) {
			for (TreePath path : treeSelection.getPathsFor(request)) {
				for (int i = path.getSegmentCount() - 1; i >= 0; i--) {
					IProject project = ProjectUtil.getProject(path.getSegment(i));
					if (project != null) {
						return project;
					}
				}
			}
		}
		return activePart instanceof IEditorPart editor ? ofEditor(editor) : null;
	}

	/**
	 * Finds the project of the open editor that shows a source viewer. The active editor is not
	 * enough: a link can be clicked in an editor next to it.
	 *
	 * @param viewer The source viewer
	 * @return The project, or null if no open editor shows the viewer
	 */
	public static IProject ofViewer(ITextViewer viewer) {
		for (IWorkbenchWindow window : PlatformUI.getWorkbench().getWorkbenchWindows()) {
			for (IWorkbenchPage page : window.getPages()) {
				for (IEditorReference reference : page.getEditorReferences()) {
					IEditorPart editor = reference.getEditor(false);
					// A text editor adapts to its source viewer, a multi-page editor to that of its visible page
					if (editor != null && Adapters.adapt(editor, ITextOperationTarget.class) == viewer) {
						return ofEditor(editor);
					}
				}
			}
		}
		return null;
	}

	private static IProject ofEditor(IEditorPart editor) {
		IFile file = Adapters.adapt(editor.getEditorInput(), IFile.class);
		return file != null ? file.getProject() : ProjectUtil.getProject(editor.getEditorInput());
	}

	/**
	 * Returns the settings to open an item in Cloud ALM with, or tells the user why there are none.
	 *
	 * @param project The project the item belongs to, or null if it is not known
	 * @param shell   The parent of the message
	 * @return Settings with a tenant and region, or null if the user was told what is missing
	 */
	public static CloudAlmConfig configToOpen(IProject project, Shell shell) {
		if (project == null && ProjectSettings.isAnyEnabled()) {
			MessageDialog.openWarning(shell, TITLE,
					"Could not determine the ABAP project, so it is not clear which Cloud ALM tenant to open.");
			return null;
		}
		if (project != null && !project.isAccessible()) {
			MessageDialog.openWarning(shell, TITLE, "The ABAP project " + project.getName()
					+ " is closed or was deleted, so it is not clear which Cloud ALM tenant to open.");
			return null;
		}
		CloudAlmConfig config = PreferenceService.getInstance().getCloudAlmConfig(project);
		if (config.hasConnectionSettings()) {
			return config;
		}
		MessageDialog.openWarning(shell, TITLE, incompleteSettings(project, "tenant and region"));
		return null;
	}

	/**
	 * Tells the user which settings are incomplete: those of the project or those of the workspace.
	 *
	 * @param project The project, or null
	 * @param missing What to enter, e.g. "tenant and region"
	 * @return The message
	 */
	static String incompleteSettings(IProject project, String missing) {
		return ProjectSettings.read(project).enabled()
				? "The Cloud ALM settings of the ABAP project " + project.getName() + " are incomplete. Please enter "
						+ missing + " in the project properties."
				: "Cloud ALM connection is not configured. Please configure " + missing + " in preferences.";
	}
}
