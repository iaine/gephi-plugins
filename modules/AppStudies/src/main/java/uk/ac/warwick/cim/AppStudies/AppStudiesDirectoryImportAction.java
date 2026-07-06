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
import org.gephi.io.processor.plugin.DefaultProcessor;
import org.gephi.io.processor.spi.Processor;

import org.gephi.project.api.ProjectController;
import org.gephi.project.api.Workspace;

import org.json.JSONObject;

import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.*;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.WindowManager;

@ActionID(category = "File", id = "uk.ac.warwick.cim.AppStudies.AppStudiesDirectoryImportAction")
@ActionRegistration(displayName = "#CTL_AppStudiesDirectoryImport")
@ActionReferences({
    @ActionReference(path = "Menu/File", position = 1550)
})
@Messages("CTL_AppStudiesDirectoryImport=Import AppStudies Directory...")
public final class AppStudiesDirectoryImportAction extends AbstractAction {

    @Override
    public void actionPerformed(ActionEvent e) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select a directory of AppStudies JSON files");

        int result = chooser.showOpenDialog(WindowManager.getDefault().getMainWindow());
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File dir = chooser.getSelectedFile();

        boolean append = false;
        ProjectController pc = Lookup.getDefault().lookup(ProjectController.class);

        if (pc.getCurrentProject() != null && pc.getCurrentWorkspace() != null) {
            NotifyDescriptor d = new NotifyDescriptor.Confirmation(
                    "Append these files to the current graph?\n\n"
                    + "Yes  - merge into the existing workspace\n"
                    + "No   - create a new workspace",
                    "AppStudies Directory Import",
                    NotifyDescriptor.YES_NO_OPTION);

            Object answer = DialogDisplayer.getDefault().notify(d);
            append = (answer == NotifyDescriptor.YES_OPTION);
        }

        importDirectory(dir, append);
    }

    public static void importDirectory(File dir) {
        importDirectory(dir, false);
    }

    public static void importDirectory(File dir, boolean append) {
        if (dir == null || !dir.isDirectory()) {
            return;
        }

        // 1. Collect files
        File[] found = dir.listFiles((d, name) -> {
            String lower = name.toLowerCase();
            return lower.endsWith(".json") || lower.endsWith(".jsonl");
        });

        if (found == null || found.length == 0) {
            return;
        }

        // 2. Sort by version
        List<File> files = new ArrayList<>();
        for (File f : found) {
            files.add(f);
        }

        files.sort(Comparator.comparingDouble(AppStudiesDirectoryImportAction::peekVersionValue));

        // 3. Workspace handling
        ProjectController pc = Lookup.getDefault().lookup(ProjectController.class);

        if (pc.getCurrentProject() == null) {
            pc.newProject();
        }

        Workspace workspace;
        if (append && pc.getCurrentWorkspace() != null) {
            workspace = pc.getCurrentWorkspace();
        } else {
            SharedVersionIndex.INSTANCE.clear();
            workspace = pc.newWorkspace(pc.getCurrentProject());
            pc.openWorkspace(workspace);
        }

        // Import each file through the AppStudies importer to get a container,
        // then process containers into the workspace. The first one uses the
        // chosen processor (replace or append); the rest always append so all
        // versions accumulate into one dynamic graph.
        //
        // Using ImportController.importFile(File, FileImporter) avoids creating
        // containers by hand and routes through the same code path as File >
        // Import, so behaviour matches single-file import exactly.
        ImportController importController = Lookup.getDefault().lookup(ImportController.class);

        boolean first = true;
        for (File f : files) {
            try {
                Container container = importController.importFile(f, new AppStudiesFileImporter());
                if (container == null) {
                    continue;
                }
                Processor processor;
                if (first && !(append && pc.getCurrentWorkspace() != null)) {
                    processor = new DefaultProcessor();
                } else {
                    processor = new AppendProcessor();
                }
                importController.process(container, processor, workspace);
                first = false;
            } catch (Exception ex) {
                System.err.println("AppStudies: failed to import " + f.getName() + ": " + ex.getMessage());
            }
        }

        AppStudiesTimelineActivator.enableForCurrentWorkspace();
    }

    // --- helpers ----------------------------------------------------------

    private static double peekVersionValue(File f) {
        try {
            String content = readAll(f).trim();
            if (content.isEmpty()) {
                return Double.POSITIVE_INFINITY;
            }

            JSONObject root;
            if (content.startsWith("{") && isSingleObject(content)) {
                root = new JSONObject(content);
            } else {
                root = new JSONObject(content.split("\\R", 2)[0].trim());
            }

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

