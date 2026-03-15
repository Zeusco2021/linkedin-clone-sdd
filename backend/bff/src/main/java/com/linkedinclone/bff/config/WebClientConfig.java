package com.linkedinclone.bff.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Value("${services.post-service.url}")
    private String postServiceUrl;

    @Value("${services.user-service.url}")
    private String userServiceUrl;

    @Value("${services.job-service.url}")
    private String jobServiceUrl;

    @Bean("postServiceClient")
    public WebClient postServiceClient(WebClient.Builder builder) {
        return builder.baseUrl(postServiceUrl).build();
    }

    @Bean("userServiceClient")
    public WebClient userServiceClient(WebClient.Builder builder) {
        return builder.baseUrl(userServiceUrl).build();
    }

    @Bean("jobServiceClient")
    public WebClient jobServiceClient(WebClient.Builder builder) {
        return builder.baseUrl(jobServiceUrl).build();
    }
}
