package com.imgpicker.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class Config {

    private String basePath;
    private String currentFolder;
    private int skipCount = 10;

    public Config() {}

    public Config(String basePath, String currentFolder) {
        this.basePath = basePath;
        this.currentFolder = currentFolder;
    }

    public String getBasePath() { return basePath; }
    public void setBasePath(String basePath) { this.basePath = basePath; }

    public String getCurrentFolder() { return currentFolder; }
    public void setCurrentFolder(String currentFolder) { this.currentFolder = currentFolder; }

    public int getSkipCount() { return skipCount; }
    public void setSkipCount(int skipCount) { this.skipCount = skipCount > 0 ? skipCount : 10; }

    @JsonIgnore
    public String getFullPath() {
        if (basePath == null || basePath.isBlank()) return currentFolder;
        if (currentFolder == null || currentFolder.isBlank()) return basePath;
        return basePath.endsWith("/") || basePath.endsWith("\\")
                ? basePath + currentFolder
                : basePath + "/" + currentFolder;
    }
}
