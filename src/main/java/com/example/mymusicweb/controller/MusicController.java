package com.example.mymusicweb.controller;

import com.example.mymusicweb.service.GoogleDriveService;
import com.example.mymusicweb.service.MusicService;
import com.google.api.services.drive.model.File;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.InputStream;
import java.net.URL;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class MusicController {

    private final MusicService musicService;
    private final GoogleDriveService googleDriveService;

    public MusicController(MusicService musicService, GoogleDriveService googleDriveService) {
        this.musicService = musicService;
        this.googleDriveService = googleDriveService;
    }

    @GetMapping("/")
    public String index(Model model, Authentication authentication) {
        System.out.println("=== INDEX METHOD CALLED ===");
        System.out.println("Authentication object: " + authentication);
        System.out.println("Is authenticated: " + (authentication != null ? authentication.isAuthenticated() : "null"));
        
        if (authentication != null && authentication.isAuthenticated()) {
            System.out.println("OAuth2 Login detected - processing user info");
            String userName = "User"; // Default fallback
            // Check if the principal is an OAuth2User
            Object principal = authentication.getPrincipal();
            System.out.println("Principal type: " + principal.getClass().getName());
            
            if (principal instanceof org.springframework.security.oauth2.core.user.OAuth2User) {
                OAuth2User oauth2User = (OAuth2User) principal;
                
                // Debug: Print all attributes to understand what Google returns
                System.out.println("=== OAUTH2 LOGIN DEBUG START ===");
                oauth2User.getAttributes().forEach((key, value) -> {
                    System.out.println("OAuth2 Attribute - " + key + ": " + value + " (Type: " + (value != null ? value.getClass().getSimpleName() : "null") + ")");
                });
                System.out.println("=== OAUTH2 LOGIN DEBUG END ===");
                
                // Get email attribute which should contain the Google email
                String emailAttr = oauth2User.getAttribute("email");
                String nameAttr = oauth2User.getAttribute("name");
                String givenNameAttr = oauth2User.getAttribute("given_name");
                String familyNameAttr = oauth2User.getAttribute("family_name");
                String subAttr = oauth2User.getAttribute("sub"); // This is usually the user ID
                
                System.out.println("OAuth2 Email: " + emailAttr);
                System.out.println("OAuth2 Name: " + nameAttr);
                System.out.println("OAuth2 Given Name: " + givenNameAttr);
                System.out.println("OAuth2 Family Name: " + familyNameAttr);
                System.out.println("OAuth2 Subject (ID): " + subAttr);
                
                // Priority order for username:
                // 1. First priority: given name (first name)
                if (givenNameAttr != null && !givenNameAttr.trim().isEmpty() && !isLikelyUserId(givenNameAttr)) {
                    userName = givenNameAttr;
                    System.out.println("Setting username to given name (first priority): " + userName);
                } else if (nameAttr != null && !nameAttr.trim().isEmpty() && !isLikelyUserId(nameAttr)) {
                    // 2. Second priority: full name
                    userName = nameAttr;
                    System.out.println("Setting username to full name (second priority): " + userName);
                } else if (emailAttr != null && emailAttr.contains("@")) {
                    // 3. Third priority: email prefix
                    userName = emailAttr.split("@")[0];
                    System.out.println("Setting username to email prefix (third priority): " + userName);
                } else {
                    // Last resort: use authentication name if it's not a numeric ID
                    userName = authentication.getName();
                    System.out.println("Setting username to auth name: " + userName);
                    if (isLikelyUserId(userName)) {
                        userName = "User";
                        System.out.println("Username was ID, setting to User");
                    }
                }
                System.out.println("Final username: " + userName);
            } else {
                userName = authentication.getName();
                System.out.println("Non-OAuth2 authentication (Principal type: " + principal.getClass().getName() + "), username: " + userName);
                // Check if it's a numeric ID and handle accordingly
                if (isLikelyUserId(userName)) {
                    userName = "User";
                    System.out.println("Username was ID, setting to User");
                }
            }
            model.addAttribute("name", userName);
            try {
                model.addAttribute("singers", getSingers(authentication));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return "index";
    }

    @GetMapping("/playlists")
    @ResponseBody
    public List<?> getPlaylists(Authentication authentication) {
        try {
            return googleDriveService.listPlaylists(authentication);
        } catch (Exception e) {
            e.printStackTrace();
            return List.of();
        }
    }

    @GetMapping("/singers")
    @ResponseBody
    public List<?> getSingers(Authentication authentication) {
        try {
            return googleDriveService.listAuthors(authentication);
        } catch (Exception e) {
            e.printStackTrace();
            return List.of();
        }
    }

    @GetMapping("/songs")
    @ResponseBody
    public List<?> getSongs(@RequestParam String id, @RequestParam String type, Authentication authentication) {
        try {
            if ("singer".equals(type)) {
                return googleDriveService.listSongsByAuthor(id, authentication);
            } else if ("playlist".equals(type)) {
                return googleDriveService.listSongsByPlaylist(id, authentication);
            }
            return List.of();
        } catch (Exception e) {
            e.printStackTrace();
            return List.of();
        }
    }

    @GetMapping("/add-song")
    public String addSongPage() {
        return "add-song";
    }

    @PostMapping("/download")
    @ResponseBody
    public Map<String, Object> downloadAndUpload(
            @RequestParam String url,
            @RequestParam String fileName,
            @RequestParam(defaultValue = "Unknown") String author,
            @RequestParam String taskId,
            Authentication authentication) {

        Map<String, Object> response = new HashMap<>();
        if (authentication == null || !authentication.isAuthenticated()) {
            response.put("error", "Please login first");
            return response;
        }

        String finalAuthor = (author == null || author.trim().isEmpty()) ? "Unknown" : author.trim();

        try {
            // Check if a file with the same name already exists in the author's folder
            List<?> existingSongs = googleDriveService.listSongsByAuthor(finalAuthor, authentication);
            boolean fileExists = existingSongs.stream()
                .anyMatch(song -> {
                    if (song instanceof File) {
                        return ((File) song).getName().equals(fileName + ".mp3");
                    } else if (song instanceof Map) {
                        return ((Map<?, ?>) song).get("name").equals(fileName + ".mp3");
                    }
                    return false;
                });
            
            if (fileExists) {
                response.put("error", "A file with the same name already exists in the " + finalAuthor + " folder. Skipping download.");
                response.put("success", false);
                return response;
            }

            // 1. Download locally (temp)
            Path filePath = musicService.downloadFromYouTube(url, fileName, taskId);

            // 2. Upload to Google Drive
            String fileId = googleDriveService.uploadMusicFile(filePath, finalAuthor, authentication);

            // 3. Cleanup
            musicService.cleanup(filePath);
            musicService.removeTask(taskId);

            response.put("message", "Success! File uploaded to Google Drive. File ID: " + fileId);
            response.put("success", true);
            response.put("songId", fileId);  // Return the song ID for adding to playlist
        } catch (Exception e) {
            e.printStackTrace();
            response.put("error", "Failed: " + e.getMessage());
            response.put("success", false);
        }

        return response;
    }

    @GetMapping("/progress")
    @ResponseBody
    public Map<String, Object> getProgress(@RequestParam String taskId) {
        Map<String, Object> response = new HashMap<>();
        response.put("progress", musicService.getProgress(taskId));
        return response;
    }

    @GetMapping("/debug/search-folder")
    @ResponseBody
    public Map<String, Object> searchFolder(@RequestParam String name, Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            List<?> results = googleDriveService.searchFolderByName(name, authentication);
            response.put("success", true);
            response.put("results", results);
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @PostMapping("/create-playlist")
    @ResponseBody
    public Map<String, Object> createPlaylist(@RequestParam String name, Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            googleDriveService.createPlaylist(name, authentication);
            response.put("success", true);
            response.put("message", "Playlist created successfully");
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @PostMapping("/create-singer")
    @ResponseBody
    public Map<String, Object> createSinger(@RequestParam String name, Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            googleDriveService.createAuthor(name, authentication);
            response.put("success", true);
            response.put("message", "Singer created successfully");
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @PostMapping("/delete-singer")
    @ResponseBody
    public Map<String, Object> deleteSinger(@RequestParam String id, Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            googleDriveService.deleteAuthor(id, authentication);
            response.put("success", true);
            response.put("message", "Singer deleted successfully");
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @PostMapping("/rename-singer")
    @ResponseBody
    public Map<String, Object> renameSinger(@RequestParam String id, @RequestParam String name, Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            googleDriveService.renameAuthor(id, name, authentication);
            response.put("success", true);
            response.put("message", "Singer renamed successfully");
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @PostMapping("/delete-playlist")
    @ResponseBody
    public Map<String, Object> deletePlaylist(@RequestParam String id, Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            googleDriveService.deletePlaylist(id, authentication);
            response.put("success", true);
            response.put("message", "Playlist deleted successfully");
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @PostMapping("/rename-playlist")
    @ResponseBody
    public Map<String, Object> renamePlaylist(@RequestParam String id, @RequestParam String name, Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            googleDriveService.renamePlaylist(id, name, authentication);
            response.put("success", true);
            response.put("message", "Playlist renamed successfully");
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @PostMapping("/add-to-playlist")
    @ResponseBody
    public Map<String, Object> addToPlaylist(
            @RequestParam String playlistId,
            @RequestParam String songId,
            Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            googleDriveService.addSongToPlaylist(playlistId, songId, authentication);
            response.put("success", true);
            response.put("message", "Song added to playlist");
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @GetMapping("/stream-song")
    public ResponseEntity<InputStreamResource> streamSong(
            @RequestParam String id,
            Authentication authentication) {
        try {
            InputStream songStream = googleDriveService.downloadSongAsStream(id, authentication);
            
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("audio/mpeg"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                    .body(new InputStreamResource(songStream));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @PostMapping("/delete-song")
    @ResponseBody
    public Map<String, Object> deleteSong(
            @RequestParam String songId,
            @RequestParam String type,  // 'author' or 'playlist'
            @RequestParam(required = false) String playlistId, // Only needed for playlist type
            Authentication authentication) {
        Map<String, Object> response = new HashMap<>();
        try {
            if ("author".equals(type) || "singer".equals(type)) {
                googleDriveService.removeSongFromAuthor(songId, authentication);
            } else if ("playlist".equals(type)) {
                if (playlistId == null || playlistId.trim().isEmpty()) {
                    response.put("success", false);
                    response.put("error", "playlistId is required when type is 'playlist'");
                    return response;
                }
                googleDriveService.removeSongFromPlaylist(playlistId, songId, authentication);
            } else {
                response.put("success", false);
                response.put("error", "Invalid type. Must be 'author' or 'playlist'");
                return response;
            }
            
            response.put("success", true);
            response.put("message", "Song deleted successfully");
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }
    
    @GetMapping("/search-youtube")
    @ResponseBody
    public Map<String, Object> searchYouTube(@RequestParam String query) {
        Map<String, Object> response = new HashMap<>();
        try {
            // Encode the query for URL
            String encodedQuery = java.net.URLEncoder.encode(query, "UTF-8");
            String searchUrl = "https://www.youtube.com/results?search_query=" + encodedQuery;
            
            // Connect to YouTube with enhanced headers to mimic a real browser
            Document doc = Jsoup.connect(searchUrl)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.5")
                .header("Accept-Encoding", "gzip, deflate")
                .header("Connection", "keep-alive")
                .header("Upgrade-Insecure-Requests", "1")
                .timeout(15000) // Increase timeout
                .followRedirects(true)
                .get();
            
            // Try multiple selectors to find video links as YouTube may change HTML structure
            Elements videoLinks = doc.select("a[href*='/watch?v=']:not(.yt-uix-sessionlink)");
            
            // If the first selector didn't work, try alternative selectors
            if (videoLinks.isEmpty()) {
                videoLinks = doc.select("[data-link-type='video']");
            }
            if (videoLinks.isEmpty()) {
                videoLinks = doc.select("ytd-video-renderer a[href*='/watch'], ytd-grid-video-renderer a[href*='/watch']");
            }
            
            if (!videoLinks.isEmpty()) {
                // Get the first video link
                Element firstVideo = videoLinks.first();
                String videoHref = firstVideo.attr("href");
                
                // Handle relative URLs
                String fullVideoUrl;
                if (videoHref.startsWith("http")) {
                    fullVideoUrl = videoHref;
                } else {
                    fullVideoUrl = "https://www.youtube.com" + videoHref;
                }
                
                response.put("success", true);
                response.put("videoUrl", fullVideoUrl);
                response.put("message", "Found first video in search results");
            } else {
                // If still couldn't find video links, try parsing for JSON in the page
                // YouTube sometimes embeds video data in JSON
                String pageHtml = doc.html();
                
                // Look for video IDs in the page HTML
                java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("/watch\\?v=([a-zA-Z0-9_-]{11})");
                java.util.regex.Matcher matcher = pattern.matcher(pageHtml);
                
                if (matcher.find()) {
                    String videoId = matcher.group(1);
                    String videoUrl = "https://www.youtube.com/watch?v=" + videoId;
                    
                    response.put("success", true);
                    response.put("videoUrl", videoUrl);
                    response.put("message", "Found first video in search results");
                } else {
                    response.put("success", false);
                    response.put("error", "No videos found in search results");
                    response.put("message", "Could not find any videos for the given query");
                }
            }
        } catch (org.jsoup.HttpStatusException e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", "HTTP error occurred while searching YouTube: " + e.getStatusCode() + " " + e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("error", "Error occurred while searching YouTube: " + e.getMessage());
        }
        return response;
    }
    
    private boolean isLikelyUserId(String name) {
        // Check if the name looks like a numeric user ID (all digits)
        return name != null && name.matches("^\\d+$");
    }
    
}
