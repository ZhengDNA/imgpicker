package com.imgpicker.service;

import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ImageService {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg", "heic", "heif"
    );

    private static final String TRASH_DIR = ".trash";

    private final ConfigService configService;

    public ImageService(ConfigService configService) {
        this.configService = configService;
    }

    /**
     * List all image file names only (lightweight).
     */
    public Map<String, Object> listImageNames() {
        File dir = new File(configService.getConfig().getFullPath());
        List<FileInfo> allImages = scanImages(dir);
        List<String> names = allImages.stream().map(FileInfo::getName).collect(Collectors.toList());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("names", names);
        result.put("total", names.size());
        return result;
    }

    /**
     * List image files in the current folder, paginated.
     */
    public Map<String, Object> listImages(int page, int size) {
        File dir = new File(configService.getConfig().getFullPath());
        List<FileInfo> allImages = scanImages(dir);

        int total = allImages.size();
        int totalPages = (int) Math.ceil((double) total / size);
        int fromIndex = (page - 1) * size;
        int toIndex = Math.min(fromIndex + size, total);

        List<FileInfo> pageItems;
        if (fromIndex >= total) {
            pageItems = Collections.emptyList();
        } else {
            pageItems = allImages.subList(fromIndex, toIndex);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("page", page);
        result.put("size", size);
        result.put("total", total);
        result.put("totalPages", totalPages);
        result.put("items", pageItems);
        return result;
    }

    /**
     * Move image to trash.
     */
    public boolean moveToTrash(String filename) {
        File dir = new File(configService.getConfig().getFullPath());
        File source = new File(dir, filename);
        if (!source.exists()) return false;

        File trashDir = new File(dir, TRASH_DIR);
        if (!trashDir.exists()) trashDir.mkdirs();

        File target = new File(trashDir, filename);
        try {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * List trashed images.
     */
    public List<FileInfo> listTrash() {
        File dir = new File(configService.getConfig().getFullPath());
        File trashDir = new File(dir, TRASH_DIR);
        if (!trashDir.exists()) return Collections.emptyList();
        return scanImages(trashDir);
    }

    /**
     * Permanently delete an image from trash.
     */
    public boolean permanentDelete(String filename) {
        File dir = new File(configService.getConfig().getFullPath());
        File trashDir = new File(dir, TRASH_DIR);
        File file = new File(trashDir, filename);
        if (!file.exists()) return false;
        return file.delete();
    }

    /**
     * Restore an image from trash back to the main folder.
     */
    public boolean restoreFromTrash(String filename) {
        File dir = new File(configService.getConfig().getFullPath());
        File trashDir = new File(dir, TRASH_DIR);
        File source = new File(trashDir, filename);
        if (!source.exists()) return false;
        File target = new File(dir, filename);
        try {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Permanently delete all images in trash.
     */
    public int permanentDeleteAll() {
        File dir = new File(configService.getConfig().getFullPath());
        File trashDir = new File(dir, TRASH_DIR);
        if (!trashDir.exists() || !trashDir.isDirectory()) return 0;
        File[] files = trashDir.listFiles();
        if (files == null) return 0;
        int deleted = 0;
        for (File f : files) {
            if (f.isFile() && f.delete()) deleted++;
        }
        return deleted;
    }

    /**
     * Get the image file for serving.
     */
    public File getImageFile(String filename) {
        File dir = new File(configService.getConfig().getFullPath());
        return new File(dir, filename);
    }

    /**
     * Get the trash image file for serving thumbnails in trash view.
     */
    public File getTrashImageFile(String filename) {
        File dir = new File(configService.getConfig().getFullPath());
        File trashDir = new File(dir, TRASH_DIR);
        return new File(trashDir, filename);
    }

    private List<FileInfo> scanImages(File dir) {
        if (!dir.exists() || !dir.isDirectory()) return Collections.emptyList();

        File[] files = dir.listFiles();
        if (files == null) return Collections.emptyList();

        return Stream.of(files)
                .filter(f -> f.isFile() && isImage(f.getName()))
                .sorted(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER))
                .map(f -> new FileInfo(f.getName(), f.length(), f.lastModified()))
                .collect(Collectors.toList());
    }

    private boolean isImage(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0) return false;
        String ext = filename.substring(dot + 1).toLowerCase();
        return IMAGE_EXTENSIONS.contains(ext);
    }

    public static class FileInfo {
        private String name;
        private long size;
        private long lastModified;

        public FileInfo() {}

        public FileInfo(String name, long size, long lastModified) {
            this.name = name;
            this.size = size;
            this.lastModified = lastModified;
        }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public long getSize() { return size; }
        public void setSize(long size) { this.size = size; }
        public long getLastModified() { return lastModified; }
        public void setLastModified(long lastModified) { this.lastModified = lastModified; }
    }
}
