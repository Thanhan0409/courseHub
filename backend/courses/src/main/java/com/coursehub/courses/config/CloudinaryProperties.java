package com.coursehub.courses.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "coursehub.cloudinary")
public class CloudinaryProperties {

    private String cloudName = "";
    private String apiKey = "";
    private String apiSecret = "";
    private String baseFolder = "coursehub";

    public boolean isConfigured() {
        return !isBlank(cloudName) && !isBlank(apiKey) && !isBlank(apiSecret);
    }

    public String getCloudName() {
        return cloudName;
    }

    public void setCloudName(String cloudName) {
        this.cloudName = cloudName == null ? "" : cloudName.trim();
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public String getApiSecret() {
        return apiSecret;
    }

    public void setApiSecret(String apiSecret) {
        this.apiSecret = apiSecret == null ? "" : apiSecret.trim();
    }

    public String getBaseFolder() {
        return isBlank(baseFolder) ? "coursehub" : baseFolder;
    }

    public void setBaseFolder(String baseFolder) {
        this.baseFolder = baseFolder == null ? "coursehub" : baseFolder.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
