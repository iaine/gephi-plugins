package uk.ac.warwick.cim.AppStudies;

import java.awt.BorderLayout;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/** Dockable window hosting the version timeline strip. */
@TopComponent.Description(
        preferredID = "AppStudiesVersionTimelineTopComponent",
        persistenceType = TopComponent.PERSISTENCE_ALWAYS
)
@TopComponent.Registration(mode = "output", openAtStartup = false)
@ActionID(category = "Window", id = "uk.ac.warwick.cim.AppStudies.AppStudiesVersionTimelineTopComponent")
@ActionReference(path = "Menu/Window", position = 545)
@TopComponent.OpenActionRegistration(
        displayName = "#CTL_AppStudiesVersionTimelineAction",
        preferredID = "AppStudiesVersionTimelineTopComponent"
)
@Messages({
    "CTL_AppStudiesVersionTimelineAction=AppStudies Version Timeline",
    "CTL_AppStudiesVersionTimelineTopComponent=Version Timeline"
})
public final class AppStudiesVersionTimelineTopComponent extends TopComponent {

    private final AppStudiesVersionTimelinePanel panel;

    public AppStudiesVersionTimelineTopComponent() {
        setLayout(new BorderLayout());
        setName(Bundle.CTL_AppStudiesVersionTimelineTopComponent());
        panel = new AppStudiesVersionTimelinePanel(SharedVersionIndex.INSTANCE.get());
        add(panel, BorderLayout.CENTER);
    }

    @Override
    protected void componentShowing() {
        super.componentShowing();
        panel.refresh();
    }
}
