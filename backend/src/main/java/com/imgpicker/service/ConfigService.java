package com.imgpicker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.imgpicker.model.Config;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;

@Service
public class ConfigService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ConfigService.class);

    @Value("${app.config-file:config.json}")
    private String configFilePath;

    private Config config;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostConstruct
    public void init() {
        File file = new File(configFilePath);
        if (file.exists()) {
            try {
                config = objectMapper.readValue(file, Config.class);
            } catch (IOException e) {
                log.error("Failed to read config file, using defaults", e);
                config = new Config("./images", "");
            }
        } else {
            config = new Config("./images", "");
            saveConfig();
        }
    }

    public Config getConfig() {
        return config;
    }

    public void updateConfig(Config newConfig) {
        this.config = newConfig;
        saveConfig();
    }

    /**
     * List subdirectories under the configured base path.
     */
    public java.util.List<String> listFolders() {
        java.util.List<String> folders = new java.util.ArrayList<>();
        folders.add(""); // root option
        String basePath = config.getBasePath();
        if (basePath == null || basePath.isBlank()) return folders;
        File baseDir = new File(basePath);
        if (!baseDir.exists() || !baseDir.isDirectory()) return folders;
        File[] children = baseDir.listFiles();
        if (children == null) return folders;
        for (File child : children) {
            if (child.isDirectory() && !child.getName().startsWith(".")) {
                folders.add(child.getName());
            }
        }
        folders.sort(String.CASE_INSENSITIVE_ORDER);
        return folders;
    }

    /**
     * Browse the filesystem at a given path for folder selection.
     * Returns current path, parent path, and list of subdirectories.
     */
    public java.util.Map<String, Object> browsePath(String path) {
        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        java.util.List<String> folders = new java.util.ArrayList<>();

        if (path == null || path.isBlank()) {
            // Root level: list drives on Windows, or / on Unix
            result.put("currentPath", "");
            result.put("parentPath", null);
            File[] roots = File.listRoots();
            if (roots != null) {
                for (File root : roots) {
                    String r = root.getAbsolutePath();
                    // Remove trailing separator for display, but keep it as value
                    folders.add(r);
                }
            }
            if (folders.isEmpty()) {
                folders.add("/");
            }
        } else {
            File dir = new File(path);
            result.put("currentPath", dir.getAbsolutePath());
            // Parent: go up unless we're at a root
            File parent = dir.getParentFile();
            if (parent != null) {
                result.put("parentPath", parent.getAbsolutePath());
            } else {
                result.put("parentPath", "");
            }

            if (dir.exists() && dir.isDirectory()) {
                File[] children = dir.listFiles();
                if (children != null) {
                    for (File child : children) {
                        if (child.isDirectory() && !child.getName().startsWith(".")) {
                            folders.add(child.getName());
                        }
                    }
                }
            }
        }

        folders.sort(String.CASE_INSENSITIVE_ORDER);
        result.put("folders", folders);
        return result;
    }

    private void saveConfig() {
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(new File(configFilePath), config);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save config", e);
        }
    }
}
