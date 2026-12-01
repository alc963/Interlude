package com.naugroup3.interlude;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class InterludeApplication {
    public static void main(String[] args) {
        SpringApplication.run(InterludeApplication.class, args);
    }
}
