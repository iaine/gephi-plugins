package uk.ac.warwick.cim.AppStudies;

import org.gephi.io.importer.api.FileType;
import org.gephi.io.importer.spi.FileImporter;
import org.gephi.io.importer.spi.FileImporterBuilder;
import org.openide.filesystems.FileObject;
import org.openide.util.lookup.ServiceProvider;

/**
 * Registers the AppStudies importer with Gephi.
 *
 * Only *.flows.jsonl files are claimed. FileObject.getExt() returns just the
 * last extension ("jsonl"), so the full name is checked instead to match the
 * compound ".flows.jsonl" suffix.
 */
@ServiceProvider(service = FileImporterBuilder.class)
public class AppStudiesFileImporterBuilder implements FileImporterBuilder {

    public static final String IDENTIFIER = "appstudies-flows";

    // No leading dot: the toolkit names files like "..._flows.jsonl" (underscore),
    // so matching ".flows.jsonl" would reject every real file.
    private static final String SUFFIX = "flows.jsonl";

    @Override
    public FileImporter buildImporter() {
        return new AppStudiesFileImporter();
    }

    @Override
    public FileType[] getFileTypes() {
        // Gephi's file chooser filters on the last extension, so .jsonl is
        // offered; isMatchingImporter() below does the precise .flows.jsonl test.
        return new FileType[]{
            new FileType(".jsonl", "AppStudies flows (*flows.jsonl)")
        };
    }

    @Override
    public boolean isMatchingImporter(FileObject fileObject) {
        String name = fileObject.getNameExt();
        return name != null && name.toLowerCase().endsWith(SUFFIX);
    }

    @Override
    public String getName() {
        return IDENTIFIER;
    }
}
