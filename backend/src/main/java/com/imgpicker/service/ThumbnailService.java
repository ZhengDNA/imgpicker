package com.imgpicker.service;

import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class ThumbnailService {

    private static final int THUMB_SIZE = 320;
    private static final int MAX_THUMBS = 1000;
    private static final String THUMB_DIR = ".thumbs";

    private final ConfigService configService;
    private final ConcurrentHashMap<String, Object> locks = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "thumbnail-gen");
        t.setDaemon(true);
        return t;
    });

    public ThumbnailService(ConfigService configService) {
        this.configService = configService;
    }

    /**
     * Get the thumbnail file for a given image name.
     */
    public File getThumbFile(String imageName) {
        File baseDir = new File(configService.getConfig().getFullPath());
        File thumbDir = new File(baseDir, THUMB_DIR);
        return new File(thumbDir, imageName + ".thumb.jpg");
    }

    /**
     * Check if a thumbnail exists for the given image.
     */
    public boolean thumbExists(String imageName) {
        return getThumbFile(imageName).exists();
    }

    /**
     * Asynchronously ensure thumbnails exist for the given image names.
     * Skips images that already have thumbnails. Thread-safe.
     */
    public void ensureThumbnails(List<String> names) {
        executor.submit(() -> {
            for (String name : names) {
                try {
                    generateThumb(name);
                } catch (Exception e) {
                    // Log but don't crash the batch
                    System.err.println("Thumbnail generation failed for: " + name + " - " + e.getMessage());
                }
            }
        });
    }

    private void generateThumb(String imageName) {
        File thumbFile = getThumbFile(imageName);
        if (thumbFile.exists()) return;

        // Per-file lock to prevent concurrent generation of the same thumbnail
        Object lock = locks.computeIfAbsent(imageName, k -> new Object());
        synchronized (lock) {
            try {
                // Double-check after acquiring lock
                if (thumbFile.exists()) return;

                File originalFile = new File(configService.getConfig().getFullPath(), imageName);
                if (!originalFile.exists()) return;

                BufferedImage original = ImageIO.read(originalFile);
                if (original == null) return;

                BufferedImage thumb = centerCropAndScale(original, THUMB_SIZE);
                if (thumb == null) return;

                File thumbDir = thumbFile.getParentFile();
                if (!thumbDir.exists()) {
                    thumbDir.mkdirs();
                }

                // Write to temp file first, then rename (atomic on same filesystem)
                File tmpFile = new File(thumbDir, imageName + ".tmp");
                ImageIO.write(thumb, "jpg", tmpFile);
                Files.move(tmpFile.toPath(), thumbFile.toPath(), StandardCopyOption.REPLACE_EXISTING);

                pruneIfNeeded(thumbDir);
            } catch (IOException e) {
                System.err.println("Thumbnail error for " + imageName + ": " + e.getMessage());
            } finally {
                locks.remove(imageName);
            }
        }
    }

    /**
     * Center-crop the image to a square, then scale to the given size.
     */
    private BufferedImage centerCropAndScale(BufferedImage original, int size) {
        int w = original.getWidth();
        int h = original.getHeight();
        int cropSize = Math.min(w, h);
        int x = (w - cropSize) / 2;
        int y = (h - cropSize) / 2;

        BufferedImage cropped = original.getSubimage(x, y, cropSize, cropSize);

        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(cropped, 0, 0, size, size, null);
        g.dispose();

        return scaled;
    }

    /**
     * Keep at most MAX_THUMBS files in the thumb directory.
     * Deletes the newest (most recently modified) files when over the limit.
     */
    private void pruneIfNeeded(File thumbDir) {
        File[] files = thumbDir.listFiles(f -> f.isFile() && f.getName().endsWith(".thumb.jpg"));
        if (files == null || files.length <= MAX_THUMBS) return;

        // Sort by lastModified descending (newest first)
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));

        // Delete the newest excess files
        for (int i = 0; i < files.length - MAX_THUMBS; i++) {
            files[i].delete();
        }
    }
}
