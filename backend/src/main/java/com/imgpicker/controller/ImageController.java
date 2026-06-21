package com.imgpicker.controller;

import com.imgpicker.service.ImageService;
import com.imgpicker.service.ThumbnailService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/images")
@CrossOrigin(origins = "*")
public class ImageController {

    private final ImageService imageService;
    private final ThumbnailService thumbnailService;

    public ImageController(ImageService imageService, ThumbnailService thumbnailService) {
        this.imageService = imageService;
        this.thumbnailService = thumbnailService;
    }

    /**
     * List all image names only (lightweight, for thumbnail strip).
     * Triggers async thumbnail generation for the first 11 images.
     */
    @GetMapping("/names")
    public ResponseEntity<Map<String, Object>> listImageNames() {
        Map<String, Object> result = imageService.listImageNames();
        // Trigger async thumbnail generation for first 11 (current ±5)
        @SuppressWarnings("unchecked")
        List<String> names = (List<String>) result.get("names");
        if (names != null && !names.isEmpty()) {
            int end = Math.min(names.size(), 11);
            thumbnailService.ensureThumbnails(names.subList(0, end));
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Serve an image file.
     */
    @GetMapping("/file")
    public ResponseEntity<Resource> getImage(@RequestParam String name) {
        File file = imageService.getImageFile(name);
        if (!file.exists()) {
            return ResponseEntity.notFound().build();
        }
        FileSystemResource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(getMediaType(file.getName()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getName() + "\"")
                .body(resource);
    }

    /**
     * Serve a thumbnail — uses pre-generated 320x320 thumb if available, falls back to original.
     */
    @GetMapping("/thumb")
    public ResponseEntity<Resource> getThumbnail(@RequestParam String name) {
        File thumbFile = thumbnailService.getThumbFile(name);
        if (thumbFile.exists()) {
            FileSystemResource resource = new FileSystemResource(thumbFile);
            return ResponseEntity.ok()
                    .contentType(MediaType.IMAGE_JPEG)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"thumb.jpg\"")
                    .body(resource);
        }
        // Fallback to original
        return getImage(name);
    }

    /**
     * Move image to trash.
     */
    @PostMapping("/trash")
    public ResponseEntity<Map<String, Object>> moveToTrash(@RequestParam String name) {
        boolean success = imageService.moveToTrash(name);
        return ResponseEntity.ok(Map.of("success", success));
    }

    /**
     * List trash images.
     */
    @GetMapping("/trash")
    public ResponseEntity<?> listTrash() {
        return ResponseEntity.ok(imageService.listTrash());
    }

    /**
     * Serve a full-size trash image for preview.
     */
    @GetMapping("/trash/file")
    public ResponseEntity<Resource> getTrashImage(@RequestParam String name) {
        File file = imageService.getTrashImageFile(name);
        if (!file.exists()) {
            return ResponseEntity.notFound().build();
        }
        FileSystemResource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(getMediaType(file.getName()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getName() + "\"")
                .body(resource);
    }

    /**
     * Serve a trash image thumbnail.
     */
    @GetMapping("/trash/thumb")
    public ResponseEntity<Resource> getTrashThumbnail(@RequestParam String name) {
        File file = imageService.getTrashImageFile(name);
        if (!file.exists()) {
            return ResponseEntity.notFound().build();
        }
        FileSystemResource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(getMediaType(file.getName()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getName() + "\"")
                .body(resource);
    }

    /**
     * Permanently delete image from trash (physical delete).
     */
    @DeleteMapping("/trash")
    public ResponseEntity<Map<String, Object>> permanentDelete(@RequestParam String name) {
        boolean success = imageService.permanentDelete(name);
        return ResponseEntity.ok(Map.of("success", success));
    }

    /**
     * Restore image from trash back to main folder.
     */
    @PostMapping("/trash/restore")
    public ResponseEntity<Map<String, Object>> restoreFromTrash(@RequestParam String name) {
        boolean success = imageService.restoreFromTrash(name);
        return ResponseEntity.ok(Map.of("success", success));
    }

    /**
     * Permanently delete ALL images from trash.
     */
    @DeleteMapping("/trash/all")
    public ResponseEntity<Map<String, Object>> permanentDeleteAll() {
        int deleted = imageService.permanentDeleteAll();
        return ResponseEntity.ok(Map.of("success", true, "deleted", deleted));
    }

    /**
     * Ensure thumbnails exist for the given image names.
     */
    @PostMapping("/thumbs/ensure")
    public ResponseEntity<Map<String, Object>> ensureThumbnails(@RequestBody Map<String, List<String>> body) {
        List<String> names = body.get("names");
        if (names != null && !names.isEmpty()) {
            thumbnailService.ensureThumbnails(names);
        }
        return ResponseEntity.ok(Map.of("success", true));
    }

    private MediaType getMediaType(String filename) {
        String ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        return switch (ext) {
            case "jpg", "jpeg" -> MediaType.IMAGE_JPEG;
            case "png" -> MediaType.IMAGE_PNG;
            case "gif" -> MediaType.IMAGE_GIF;
            case "webp" -> MediaType.parseMediaType("image/webp");
            case "svg" -> MediaType.parseMediaType("image/svg+xml");
            case "bmp" -> MediaType.parseMediaType("image/bmp");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}
