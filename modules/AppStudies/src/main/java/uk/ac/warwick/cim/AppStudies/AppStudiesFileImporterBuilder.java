/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package uk.ac.warwick.cim.AppStudies;

import org.gephi.io.importer.api.FileType;
import org.gephi.io.importer.spi.FileImporter;
import org.gephi.io.importer.spi.FileImporterBuilder;

import org.openide.filesystems.FileObject;
import org.openide.util.lookup.ServiceProvider;

@ServiceProvider(service = FileImporterBuilder.class)
public class AppStudiesFileImporterBuilder implements FileImporterBuilder {

    @Override
    public FileImporter buildImporter() {
        return new AppStudiesFileImporter();
    }

    @Override
    public FileType[] getFileTypes() {
        return new FileType[]{
            new FileType(".json", "AppStudies JSON"),
            new FileType(".jsonl", "AppStudies JSONL")
        };
    }

    @Override
    public boolean isMatchingImporter(FileObject fileObject) {
        String ext = fileObject.getExt();
        return "json".equalsIgnoreCase(ext)
            || "jsonl".equalsIgnoreCase(ext);
    }
    
    @Override
    public String getName() {
        return "AppStudies";
    }
}
