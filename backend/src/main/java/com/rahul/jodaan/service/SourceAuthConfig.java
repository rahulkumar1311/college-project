package com.rahul.jodaan.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Loads optional API keys safely from environment variables first,
 * then from local config/source-api.properties (gitignored).
 * Never hardcodes secrets and never logs or exposes secret values.
 */
public class SourceAuthConfig {

    private final Properties fileProps = new Properties();

    public SourceAuthConfig() {
        loadLocalProperties(Paths.get("config", "source-api.properties"));
    }

    public SourceAuthConfig(Path propertiesPath) {
        loadLocalProperties(propertiesPath);
    }

    private void loadLocalProperties(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try (InputStream in = Files.newInputStream(path)) {
            fileProps.load(in);
        } catch (IOException e) {
            System.err.println("[SourceAuthConfig] Could not read optional config file (continuing with env/defaults).");
        }
    }

    /**
     * Reads a key from System.getenv first, then local properties file.
     */
    public String getKey(String keyName) {
        if (keyName == null || keyName.isBlank()) return null;
        String envVal = System.getenv(keyName);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String fileVal = fileProps.getProperty(keyName);
        if (fileVal != null && !fileVal.isBlank()) {
            return fileVal.trim();
        }
        return null;
    }

    public boolean hasKey(String keyName) {
        return getKey(keyName) != null;
    }

    public boolean isDevpostConfigured() {
        return hasKey("DEVPOST_API_KEY");
    }

    public boolean isHackerEarthConfigured() {
        return hasKey("HACKEREARTH_API_KEY");
    }

    public boolean isCustomFeedConfigured() {
        return hasKey("CUSTOM_FEED_URL") && hasKey("CUSTOM_FEED_API_KEY");
    }

    /**
     * Returns a human-readable connection status without ever revealing secret values.
     */
    public String getConnectionStatus(String sourceName, String accessMethod) {
        String method = accessMethod == null ? "" : accessMethod.trim().toUpperCase();
        String name = sourceName == null ? "" : sourceName.trim().toLowerCase();

        if ("API_KEY".equals(method)) {
            if (name.contains("devpost")) {
                return isDevpostConfigured() ? "Connected" : "API key not configured";
            }
            if (name.contains("hackerearth")) {
                return isHackerEarthConfigured() ? "Connected" : "API key not configured";
            }
            return isCustomFeedConfigured() ? "Connected" : "API key not configured";
        }
        if ("PUBLIC_FEED".equals(method)) {
            return "Connected";
        }
        if ("CSV_IMPORT".equals(method) || "JSON_IMPORT".equals(method)) {
            return "Import only";
        }
        return "Link only";
    }
}
