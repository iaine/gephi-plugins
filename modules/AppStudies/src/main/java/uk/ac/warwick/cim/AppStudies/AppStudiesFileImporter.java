package uk.ac.warwick.cim.AppStudies;

import java.io.BufferedReader;
import java.io.Reader;

import org.gephi.graph.api.TimeRepresentation;
import org.gephi.io.importer.api.ContainerLoader;
import org.gephi.io.importer.api.EdgeDirectionDefault;
import org.gephi.io.importer.api.Report;
import org.gephi.io.importer.spi.FileImporter;

import org.json.JSONObject;

/**
 * Single-file importer for AppStudies *.flows.jsonl files.
 *
 * execute() only fills the ContainerLoader it is handed - it does not touch the
 * live GraphModel, create workspaces, or take graph locks. Gephi's processor
 * moves the drafts into the workspace afterwards.
 */
public class AppStudiesFileImporter implements FileImporter {

    private Reader reader;
    private ContainerLoader container;
    private final Report report = new Report();

    @Override
    public void setReader(Reader reader) {
        this.reader = reader;
    }

    @Override
    public boolean execute(ContainerLoader loader) {
        this.container = loader;
        try {
            // Directed graph: the flows links are source -> target.
            container.setEdgeDefault(EdgeDirectionDefault.DIRECTED);
            // Per-version timestamps require the TIMESTAMP representation.
            container.setTimeRepresentation(TimeRepresentation.TIMESTAMP);

            AppStudiesGraphBuilder.declareColumns(container);

            String content = readAll(reader).trim();
            if (content.isEmpty()) {
                return true;
            }

            if (isSingleObject(content)) {
                AppStudiesGraphBuilder.addDocument(container, new JSONObject(content), report);
            } else {
                for (String l : content.split("\\R")) {
                    String t = l.trim();
                    if (!t.isEmpty()) {
                        AppStudiesGraphBuilder.addDocument(container, new JSONObject(t), report);
                    }
                }
            }
            return true;

        } catch (Exception e) {
            report.log("AppStudies import failed: " + e.getMessage());
            return false;
        }
    }

    @Override
    public Report getReport() {
        return report;
    }

    @Override
    public ContainerLoader getContainer() {
        return container;
    }

    private static String readAll(Reader reader) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(reader)) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    private boolean isSingleObject(String content) {
        try {
            new JSONObject(content);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
