package uk.ac.warwick.cim.AppStudies;

import java.awt.BorderLayout;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.windows.TopComponent;

@TopComponent.Description(
        preferredID = "AppStudiesVersionTimelineTopComponent",
        persistenceType = TopComponent.PERSISTENCE_ALWAYS
)
@TopComponent.Registration(mode = "output", openAtStartup = false)
@ActionID(category = "Window", id = "uk.ac.warwick.cim.AppStudies.AppStudiesVersionTimelineTopComponent")
@ActionReference(path = "Menu/Window", position = 545)
@TopComponent.OpenActionRegistration(
        displayName = "AppStudies Version Timeline",
        preferredID = "AppStudiesVersionTimelineTopComponent"
)
public final class AppStudiesVersionTimelineTopComponent extends TopComponent {

    private final AppStudiesVersionTimelinePanel panel;

    public AppStudiesVersionTimelineTopComponent() {
        setLayout(new BorderLayout());

        // ✅ No Bundle dependency anymore
        setName("Version Timeline");

        panel = new AppStudiesVersionTimelinePanel(SharedVersionIndex.INSTANCE.get());
        add(panel, BorderLayout.CENTER);
    }

    @Override
    protected void componentShowing() {
        super.componentShowing();
        panel.refresh();
    }
}
