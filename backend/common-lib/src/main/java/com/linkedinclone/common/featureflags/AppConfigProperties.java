package com.linkedinclone.common.featureflags;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for AWS AppConfig integration.
 * Bind via: aws.appconfig.* in application.yml
 */
@ConfigurationProperties(prefix = "aws.appconfig")
public class AppConfigProperties {

    private String appId;
    private String configProfileId;
    private String environmentId;
    private String region;

    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }

    public String getConfigProfileId() { return configProfileId; }
    public void setConfigProfileId(String configProfileId) { this.configProfileId = configProfileId; }

    public String getEnvironmentId() { return environmentId; }
    public void setEnvironmentId(String environmentId) { this.environmentId = environmentId; }

    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
}
