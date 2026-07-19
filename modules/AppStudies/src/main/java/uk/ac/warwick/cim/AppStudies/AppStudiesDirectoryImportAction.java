package uk.ac.warwick.cim.AppStudies;

import java.awt.event.ActionEvent;
import java.io.File;
import java.io.FileReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.JFileChooser;

import org.gephi.io.importer.api.Container;
import org.gephi.io.importer.api.ImportController;
import org.gephi.io.processor.plugin.AppendProcessor;

import org.gephi.project.api.ProjectController;
import org.gephi.project.api.Workspace;

import org.json.JSONObject;

import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.WindowManager;

/**
 * Imports a directory of AppStudies *.flows.jsonl files into one graph.
 *
 * Files are sorted by app version and appended into the CURRENT workspace, which
 * Gephi has already initialised normally. The action deliberately does not
 * create or reconfigure workspaces itself.
 */
@ActionID(category = "File", id = "uk.ac.warwick.cim.AppStudies.AppStudiesDirectoryImportAction")
@ActionRegistration(displayName = "#CTL_AppStudiesDirectoryImport")
@ActionReferences({
    @ActionReference(path = "Menu/File", position = 1550)
})
@Messages("CTL_AppStudiesDirectoryImport=Import AppStudies Directory...")
public final class AppStudiesDirectoryImportAction extends AbstractAction {

    // No leading dot: the toolkit names files like "..._flows.jsonl" (underscore).
    private static final String SUFFIX = "flows.jsonl";

    @Override
    public void actionPerformed(ActionEvent e) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select a directory of AppStudies flows.jsonl files");

        int result = chooser.showOpenDialog(WindowManager.getDefault().getMainWindow());
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }
        importDirectory(chooser.getSelectedFile());
    }

    public static void importDirectory(File dir) {
        if (dir == null || !dir.isDirectory()) {
            return;
        }

        File[] found = dir.listFiles((d, name) -> name.toLowerCase().endsWith(SUFFIX));
        if (found == null || found.length == 0) {
            System.out.println("AppStudies: no *flows.jsonl files in " + dir);
            return;
        }

        List<File> files = new ArrayList<>();
        for (File f : found) {
            files.add(f);
        }
        files.sort(Comparator.comparingDouble(AppStudiesDirectoryImportAction::peekVersionValue));

        // Use the current workspace, which Gephi has initialised normally.
        ProjectController pc = Lookup.getDefault().lookup(ProjectController.class);
        if (pc.getCurrentProject() == null) {
            pc.newProject();
        }
        if (pc.getCurrentWorkspace() == null) {
            pc.newWorkspace(pc.getCurrentProject());
        }
        Workspace workspace = pc.getCurrentWorkspace();

        ImportController importController = Lookup.getDefault().lookup(ImportController.class);

        System.out.println("AppStudies: found " + files.size() + " file(s) to import");

        for (File f : files) {
            try {
                Container container = importController.importFile(f, new AppStudiesFileImporter());
                if (container == null) {
                    System.out.println("AppStudies: " + f.getName() + " -> null container");
                    continue;
                }
                importController.process(container, new AppendProcessor(), workspace);
                System.out.println("AppStudies: imported " + f.getName());
            } catch (Exception ex) {
                System.err.println("AppStudies: failed " + f.getName() + ": " + ex.getMessage());
                ex.printStackTrace();
            }
        }

        AppStudiesTimelineActivator.enableForCurrentWorkspace();
    }

    /** Read a file's app version for sorting; unreadable files sort last. */
    private static double peekVersionValue(File f) {
        try {
            String content = readAll(f).trim();
            if (content.isEmpty()) {
                return Double.POSITIVE_INFINITY;
            }
            JSONObject root = content.startsWith("{") && isSingleObject(content)
                    ? new JSONObject(content)
                    : new JSONObject(content.split("\\R", 2)[0].trim());
            JSONObject app = root.optJSONObject("app");
            String v = (app != null) ? app.optString("version", null) : null;
            if (v == null || v.isEmpty()) {
                v = root.optString("toolkit_version", "0");
            }
            return AppStudiesVersionMapper.toDouble(v);
        } catch (Exception ex) {
            return Double.POSITIVE_INFINITY;
        }
    }

    private static boolean isSingleObject(String content) {
        try {
            new JSONObject(content);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static String readAll(File f) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (Reader r = new FileReader(f)) {
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) != -1) {
                sb.append(buf, 0, n);
            }
        }
        return sb.toString();
    }
}
