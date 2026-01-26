package com.example.mymusicweb.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.Environment;

@Configuration
@PropertySource(value = "classpath:application.yml", ignoreResourceNotFound = true)
public class AppSecurityConfig {

    private final Environment env;

    public AppSecurityConfig(Environment env) {
        this.env = env;
    }

    public String getGoogleClientId() {
        return env.getProperty("spring.security.oauth2.client.registration.google.client-id", "");
    }

    public String getGoogleClientSecret() {
        return env.getProperty("spring.security.oauth2.client.registration.google.client-secret", "");
    }
}