package com.example.mymusicweb.utils;

import com.example.mymusicweb.config.AppProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.stream.Stream;

/**
 * Scheduled cleanup task to remove old temporary files
 */
@Component
public class CleanupTask {
    
    private final String TEMP_DOWNLOAD_DIR;
    
    public CleanupTask(AppProperties appProperties) {
        this.TEMP_DOWNLOAD_DIR = appProperties.getTempDownloadDir();
    }
    private static final long MAX_FILE_AGE_DAYS = 1; // Delete files older than 1 day
    
    /**
     * Scheduled task to clean up old temporary files
     * Runs daily at 2 AM
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanupOldTempFiles() {
        try {
            Path tempDir = Paths.get(TEMP_DOWNLOAD_DIR);
            if (!Files.exists(tempDir)) {
                return;
            }
            
            Instant cutoffTime = Instant.now().minus(MAX_FILE_AGE_DAYS, ChronoUnit.DAYS);
            
            try (Stream<Path> stream = Files.walk(tempDir)) {
                stream.filter(Files::isRegularFile)
                      .filter(path -> {
                          try {
                              return Files.getLastModifiedTime(path).toInstant().isBefore(cutoffTime);
                          } catch (IOException e) {
                              return false; // Don't delete if we can't check the timestamp
                          }
                      })
                      .forEach(path -> {
                          try {
                              System.out.println("Deleting old temp file: " + path);
                              FileUtils.safeDelete(path);
                          } catch (IOException e) {
                              System.err.println("Could not delete temp file: " + path + ", error: " + e.getMessage());
                          }
                      });
            }
            
            // Also try to remove empty directories
            try (Stream<Path> stream = Files.walk(tempDir)) {
                stream.filter(Files::isDirectory)
                      .sorted((p1, p2) -> -p1.compareTo(p2)) // Sort in reverse order to delete subdirectories first
                      .filter(path -> {
                          try {
                              return !path.equals(tempDir) && Files.list(path).count() == 0;
                          } catch (IOException e) {
                              return false;
                          }
                      })
                      .forEach(path -> {
                          try {
                              Files.deleteIfExists(path);
                          } catch (IOException e) {
                              System.err.println("Could not delete empty directory: " + path + ", error: " + e.getMessage());
                          }
                      });
            }
            
        } catch (IOException e) {
            System.err.println("Error during scheduled cleanup: " + e.getMessage());
        }
    }
    
    /**
     * Manual cleanup method that can be called when needed
     */
    public void manualCleanup() {
        cleanupOldTempFiles();
    }
}