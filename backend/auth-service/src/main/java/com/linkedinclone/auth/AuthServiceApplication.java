package com.linkedinclone.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import com.linkedinclone.auth.config.OAuth2Config;

@SpringBootApplication(scanBasePackages = {
        "com.linkedinclone.auth",
        "com.linkedinclone.common"
})
@EntityScan(basePackages = {
        "com.linkedinclone.auth.domain.model",
        "com.linkedinclone.common.outbox"
})
@EnableJpaRepositories(basePackages = {
        "com.linkedinclone.auth.repository",
        "com.linkedinclone.common.outbox"
})
@EnableConfigurationProperties(OAuth2Config.class)
public class AuthServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
