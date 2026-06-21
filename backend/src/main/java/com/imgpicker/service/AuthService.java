package com.imgpicker.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    @Value("${app.credentials-file:credentials.json}")
    private String credentialsFile;

    @Value("${app.auth.token-expire-minutes:1440}")
    private int tokenExpireMinutes;

    private final Map<String, String> users = new ConcurrentHashMap<>();
    private final Map<String, TokenInfo> tokens = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @PostConstruct
    public void init() {
        loadCredentials();
    }

    private void loadCredentials() {
        File file = new File(credentialsFile);
        if (!file.exists()) {
            // Create default credentials file
            try {
                List<Map<String, String>> defaultUsers = new ArrayList<>();
                Map<String, String> admin = new LinkedHashMap<>();
                admin.put("username", "admin");
                admin.put("password", passwordEncoder.encode("admin123"));
                defaultUsers.add(admin);
                objectMapper.writerWithDefaultPrettyPrinter().writeValue(file, defaultUsers);
                System.out.println("Created default credentials file: " + credentialsFile);
            } catch (IOException e) {
                System.err.println("Failed to create credentials file: " + e.getMessage());
            }
        }

        try {
            List<Map<String, String>> userList = objectMapper.readValue(file,
                    new TypeReference<List<Map<String, String>>>() {});
            users.clear();
            for (Map<String, String> u : userList) {
                users.put(u.get("username"), u.get("password"));
            }
            System.out.println("Loaded " + users.size() + " user(s) from " + credentialsFile);
        } catch (IOException e) {
            System.err.println("Failed to load credentials: " + e.getMessage());
        }
    }

    /**
     * Authenticate user and return a token.
     */
    public String login(String username, String password) {
        String storedHash = users.get(username);
        if (storedHash == null) return null;
        if (!passwordEncoder.matches(password, storedHash)) return null;

        String token = UUID.randomUUID().toString();
        tokens.put(token, new TokenInfo(username, System.currentTimeMillis()));
        return token;
    }

    /**
     * Validate a token and return the username, or null if invalid/expired.
     */
    public String validateToken(String token) {
        TokenInfo info = tokens.get(token);
        if (info == null) return null;
        long age = System.currentTimeMillis() - info.createdAt;
        if (age > tokenExpireMinutes * 60_000L) {
            tokens.remove(token);
            return null;
        }
        // Refresh timestamp on activity
        info.createdAt = System.currentTimeMillis();
        return info.username;
    }

    /**
     * Remove a token (logout).
     */
    public void logout(String token) {
        tokens.remove(token);
    }

    /**
     * List all usernames.
     */
    public List<String> listUsers() {
        return new ArrayList<>(users.keySet());
    }

    /**
     * Add a new user.
     */
    public boolean addUser(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) return false;
        if (users.containsKey(username)) return false;
        users.put(username, passwordEncoder.encode(password));
        saveCredentials();
        return true;
    }

    /**
     * Delete a user. Cannot delete the last remaining user.
     */
    public boolean deleteUser(String username, String currentUser) {
        if (username == null || username.equals(currentUser)) return false;
        if (users.size() <= 1) return false;
        if (users.remove(username) != null) {
            saveCredentials();
            return true;
        }
        return false;
    }

    /**
     * Change password for a user. Requires old password verification.
     */
    public boolean changePassword(String username, String oldPassword, String newPassword) {
        String storedHash = users.get(username);
        if (storedHash == null) return false;
        if (!passwordEncoder.matches(oldPassword, storedHash)) return false;
        if (newPassword == null || newPassword.isBlank()) return false;
        users.put(username, passwordEncoder.encode(newPassword));
        saveCredentials();
        return true;
    }

    private synchronized void saveCredentials() {
        try {
            List<Map<String, String>> userList = new ArrayList<>();
            for (Map.Entry<String, String> e : users.entrySet()) {
                Map<String, String> u = new LinkedHashMap<>();
                u.put("username", e.getKey());
                u.put("password", e.getValue());
                userList.add(u);
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(new File(credentialsFile), userList);
        } catch (IOException e) {
            System.err.println("Failed to save credentials: " + e.getMessage());
        }
    }

    private static class TokenInfo {
        String username;
        long createdAt;
        TokenInfo(String username, long createdAt) {
            this.username = username;
            this.createdAt = createdAt;
        }
    }
}
