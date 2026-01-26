package com.example.mymusicweb.utils;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;

/**
 * Utility class for file operations
 */
public class FileUtils {
    
    /**
     * Safely deletes a file or directory
     * If it's a directory, it will recursively delete all contents first
     * @param path The path to delete
     * @throws IOException if deletion fails
     */
    public static void safeDelete(Path path) throws IOException {
        if (path == null || !Files.exists(path)) {
            return; // Nothing to delete
        }
        
        if (Files.isDirectory(path)) {
            // Recursively delete directory contents first
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(path)) {
                for (Path child : stream) {
                    safeDelete(child);
                }
            }
            
            // Now delete the empty directory
            Files.deleteIfExists(path);
        } else {
            // Delete file directly
            Files.deleteIfExists(path);
        }
    }
    
    /**
     * Checks if a path is a subdirectory of another path (for security purposes)
     * @param parent The parent directory
     * @param child The potential child path
     * @return true if child is a subdirectory of parent, false otherwise
     * @throws IOException if there's an error accessing the paths
     */
    public static boolean isSubdirectory(Path parent, Path child) throws IOException {
        Path normalizedParent = parent.normalize();
        Path normalizedChild = child.normalize();
        
        return normalizedChild.startsWith(normalizedParent);
    }
    
    /**
     * Validates that a filename is safe (doesn't contain directory traversal characters)
     * @param filename The filename to validate
     * @return true if the filename is safe, false otherwise
     */
    public static boolean isValidFilename(String filename) {
        if (filename == null || filename.contains("..") || filename.contains("/.") || filename.contains("./")) {
            return false;
        }
        return true;
    }
    
    /**
     * Gets the size of a directory in bytes
     * @param dir The directory to measure
     * @return The size in bytes
     * @throws IOException if there's an error accessing the directory
     */
    public static long getDirectorySize(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        
        return Files.walk(dir)
                .filter(Files::isRegularFile)
                .mapToLong(path -> {
                    try {
                        return Files.size(path);
                    } catch (IOException e) {
                        return 0L;
                    }
                })
                .sum();
    }
}