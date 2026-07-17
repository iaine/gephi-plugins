package uk.ac.warwick.cim.AppStudies;

import org.gephi.graph.api.GraphController;
import org.gephi.graph.api.GraphModel;
import org.gephi.graph.api.TimeFormat;
import org.gephi.timeline.api.TimelineController;
import org.openide.util.Lookup;

/** Enables Gephi's Timeline for the current workspace after an import. */
public final class AppStudiesTimelineActivator {

    private AppStudiesTimelineActivator() {
    }

    public static void enableForCurrentWorkspace() {
        GraphController gc = Lookup.getDefault().lookup(GraphController.class);
        GraphModel model = gc.getGraphModel();
        if (model == null) {
            return;
        }
        model.setTimeFormat(TimeFormat.DOUBLE);

        TimelineController timeline = Lookup.getDefault().lookup(TimelineController.class);
        if (timeline != null) {
            timeline.setEnabled(true);
        }
    }
}
