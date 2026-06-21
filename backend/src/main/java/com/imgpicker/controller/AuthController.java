package com.imgpicker.controller;

import com.imgpicker.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String password = body.get("password");
        if (username == null || password == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Missing username or password"));
        }
        String token = authService.login(username, password);
        if (token == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Invalid credentials"));
        }
        return ResponseEntity.ok(Map.of("token", token, "username", username));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(@RequestHeader("Authorization") String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            authService.logout(authHeader.substring(7));
        }
        return ResponseEntity.ok(Map.of("success", true));
    }

    /**
     * List all users.
     */
    @GetMapping("/users")
    public ResponseEntity<?> listUsers() {
        return ResponseEntity.ok(Map.of("users", authService.listUsers()));
    }

    /**
     * Add a new user.
     */
    @PostMapping("/users")
    public ResponseEntity<Map<String, Object>> addUser(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String password = body.get("password");
        boolean ok = authService.addUser(username, password);
        if (!ok) {
            return ResponseEntity.badRequest().body(Map.of("error", "User already exists or invalid input"));
        }
        return ResponseEntity.ok(Map.of("success", true));
    }

    /**
     * Delete a user.
     */
    @DeleteMapping("/users/{username}")
    public ResponseEntity<Map<String, Object>> deleteUser(
            @PathVariable String username,
            @RequestHeader("Authorization") String authHeader) {
        String currentUser = authService.validateToken(authHeader.startsWith("Bearer ")
                ? authHeader.substring(7) : "");
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        boolean ok = authService.deleteUser(username, currentUser);
        if (!ok) {
            return ResponseEntity.badRequest().body(Map.of("error", "Cannot delete this user"));
        }
        return ResponseEntity.ok(Map.of("success", true));
    }

    /**
     * Change password for the current user.
     */
    @PutMapping("/password")
    public ResponseEntity<Map<String, Object>> changePassword(
            @RequestBody Map<String, String> body,
            @RequestHeader("Authorization") String authHeader) {
        String currentUser = authService.validateToken(authHeader.startsWith("Bearer ")
                ? authHeader.substring(7) : "");
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Unauthorized"));
        }
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        boolean ok = authService.changePassword(currentUser, oldPassword, newPassword);
        if (!ok) {
            return ResponseEntity.badRequest().body(Map.of("error", "Old password incorrect or invalid new password"));
        }
        return ResponseEntity.ok(Map.of("success", true));
    }
}
