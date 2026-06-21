package com.imgpicker.controller;

import com.imgpicker.model.Config;
import com.imgpicker.service.ConfigService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/config")
@CrossOrigin(origins = "*")
public class ConfigController {

    private final ConfigService configService;

    public ConfigController(ConfigService configService) {
        this.configService = configService;
    }

    @GetMapping
    public ResponseEntity<Config> getConfig() {
        return ResponseEntity.ok(configService.getConfig());
    }

    @PutMapping
    public ResponseEntity<Config> updateConfig(@RequestBody Config config) {
        configService.updateConfig(config);
        return ResponseEntity.ok(configService.getConfig());
    }

    @GetMapping("/folders")
    public ResponseEntity<java.util.List<String>> listFolders() {
        return ResponseEntity.ok(configService.listFolders());
    }

    @GetMapping("/browse")
    public ResponseEntity<java.util.Map<String, Object>> browsePath(
            @RequestParam(defaultValue = "") String path) {
        return ResponseEntity.ok(configService.browsePath(path));
    }
}
