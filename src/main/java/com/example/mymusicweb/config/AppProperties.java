package com.example.mymusicweb.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    
    private String tempDownloadDir = "temp_downloads";
    
    // Getter and setter for tempDownloadDir
    public String getTempDownloadDir() {
        return tempDownloadDir;
    }
    
    public void setTempDownloadDir(String tempDownloadDir) {
        this.tempDownloadDir = tempDownloadDir;
    }
}