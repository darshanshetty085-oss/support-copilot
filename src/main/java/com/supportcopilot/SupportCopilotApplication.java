package com.supportcopilot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SupportCopilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(SupportCopilotApplication.class, args);
    }
}
