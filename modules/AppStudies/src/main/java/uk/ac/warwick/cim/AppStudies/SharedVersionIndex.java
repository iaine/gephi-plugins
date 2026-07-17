package uk.ac.warwick.cim.AppStudies;

/** Process-wide singleton holding versions seen during the most recent import. */
public enum SharedVersionIndex {

    INSTANCE;

    private final AppStudiesVersionIndex index = new AppStudiesVersionIndex();

    public AppStudiesVersionIndex get() {
        return index;
    }

    public void add(String version) {
        if (version != null && !version.isEmpty()) {
            index.add(version);
        }
    }

    public void clear() {
        index.clear();
    }
}
