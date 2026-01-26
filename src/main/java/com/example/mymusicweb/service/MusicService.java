package com.example.mymusicweb.service;

import com.example.mymusicweb.config.AppProperties;
import com.example.mymusicweb.utils.FileUtils;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class MusicService {

    private final String TEMP_DOWNLOAD_DIR;
    
    public MusicService(AppProperties appProperties) {
        this.TEMP_DOWNLOAD_DIR = appProperties.getTempDownloadDir();
        try {
            Files.createDirectories(Paths.get(TEMP_DOWNLOAD_DIR));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    private final Map<String, Double> progressMap = new ConcurrentHashMap<>();



    public Path downloadFromYouTube(String videoUrl, String fileName, String taskId) throws IOException {
        // Find project root (where yt-dlp.exe and ffmpeg/ are located)
        Path currentPath = Paths.get("").toAbsolutePath();
        Path projectRoot = currentPath;
        
        // If we are in web-app folder, move up one level
        if (currentPath.getFileName().toString().equals("web-app")) {
            projectRoot = currentPath.getParent();
        }

        String ytDlpPath = projectRoot.resolve("yt-dlp.exe").toString();
        String ffmpegPath = projectRoot.resolve("ffmpeg/bin").toString();

        String uniqueId = UUID.randomUUID().toString();
        Path outputDir = Paths.get(TEMP_DOWNLOAD_DIR, uniqueId);
        Files.createDirectories(outputDir);

        if (!fileName.toLowerCase().endsWith(".mp3")) {
            fileName = fileName + ".mp3";
        }

        Path outputMp3 = outputDir.resolve(fileName);
        String base = outputMp3.toString().substring(0, outputMp3.toString().length() - 4);

        List<String> cmd = List.of(
                ytDlpPath,
                "--ffmpeg-location", ffmpegPath,
                "--no-playlist",
                "-f", "bestaudio/best",
                "-x",
                "--audio-format", "mp3",
                "--audio-quality", "0",
                "--newline", "--force-overwrites",
                "-o", base + ".%(ext)s",
                videoUrl
        );

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);

        progressMap.put(taskId, 0.0);
        Pattern progressPattern = Pattern.compile("\\[download\\]\\s+([0-9.]+)%");

        try {
            Process p = pb.start();
            
            // Read output to avoid hang and for debugging
            StringBuilder output = new StringBuilder();
            try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("yt-dlp: " + line);
                    output.append(line).append("\n");

                    Matcher matcher = progressPattern.matcher(line);
                    if (matcher.find()) {
                        try {
                            double progress = Double.parseDouble(matcher.group(1));
                            progressMap.put(taskId, progress);
                        } catch (NumberFormatException e) {
                            // ignore
                        }
                    }
                }
            }

            boolean finished = p.waitFor(20, TimeUnit.MINUTES);
            if (!finished) {
                p.destroyForcibly();
                throw new IOException("Conversion timed out");
            }

            if (p.exitValue() != 0) {
                throw new IOException("yt-dlp failed with exit code: " + p.exitValue() + ". Details: " + output.toString());
            }

            if (!Files.exists(outputMp3)) {
                throw new IOException("MP3 file was not created");
            }

            progressMap.put(taskId, 100.0);
            return outputMp3;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Download interrupted", e);
        }
    }

    public Double getProgress(String taskId) {
        return progressMap.getOrDefault(taskId, -1.0);
    }

    public void removeTask(String taskId) {
        progressMap.remove(taskId);
    }

    public void cleanup(Path filePath) {
        try {
            // 验证路径以防止路径遍历攻击
            if (filePath != null && filePath.normalize().startsWith(Paths.get(TEMP_DOWNLOAD_DIR))) {
                // 使用FileUtils安全删除文件
                FileUtils.safeDelete(filePath);
                
                // 尝试删除父目录（仅当目录为空时）
                Path parentDir = filePath.getParent();
                if (parentDir != null && !parentDir.toString().equals(TEMP_DOWNLOAD_DIR)) {
                    // 检查目录是否为空
                    try {
                        if (Files.list(parentDir).count() == 0) {
                            Files.deleteIfExists(parentDir);
                        }
                    } catch (IOException e) {
                        // 如果无法列出目录内容或删除目录，忽略错误
                        System.err.println("Could not clean up parent directory: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
