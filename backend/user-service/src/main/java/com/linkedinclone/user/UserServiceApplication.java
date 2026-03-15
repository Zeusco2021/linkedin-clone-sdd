package com.linkedinclone.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.linkedinclone.user", "com.linkedinclone.common"})
@EntityScan(basePackages = {
        "com.linkedinclone.user.domain.model",
        "com.linkedinclone.common.outbox"
})
@EnableJpaRepositories(basePackages = {
        "com.linkedinclone.user.repository",
        "com.linkedinclone.common.outbox"
})
@EnableScheduling
public class UserServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
