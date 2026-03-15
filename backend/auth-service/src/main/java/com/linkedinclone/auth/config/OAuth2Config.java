package com.linkedinclone.auth.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
@ConfigurationProperties(prefix = "oauth2")
@Getter
@Setter
public class OAuth2Config {

    private Provider google = new Provider();
    private Provider github = new Provider();

    @Bean
    public RestTemplate oAuth2RestTemplate() {
        return new RestTemplate();
    }

    @Getter
    @Setter
    public static class Provider {
        private String clientId;
        private String clientSecret;
    }
}
