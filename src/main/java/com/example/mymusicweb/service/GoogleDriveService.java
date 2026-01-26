package com.example.mymusicweb.service;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.HttpRequestInitializer;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.InputStreamContent;
import com.google.api.client.http.ByteArrayContent;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.stereotype.Service;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Collections;
import java.util.List;

@Service
public class GoogleDriveService {

    private final OAuth2AuthorizedClientService authorizedClientService;
    private final CacheService cacheService;
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();

    public GoogleDriveService(OAuth2AuthorizedClientService authorizedClientService, CacheService cacheService) {
        this.authorizedClientService = authorizedClientService;
        this.cacheService = cacheService;
    }

    // 获取用户ID的辅助方法
    private String getUserId(Authentication authentication) {
        OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
        return oauthToken.getName(); // OAuth2 token的name通常包含用户唯一标识
    }

    private Drive getDriveService(Authentication authentication) throws IOException, GeneralSecurityException {
        OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
        OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient(
                oauthToken.getAuthorizedClientRegistrationId(),
                oauthToken.getName());

        String accessToken = client.getAccessToken().getTokenValue();

        HttpTransport httpTransport = GoogleNetHttpTransport.newTrustedTransport();
        HttpRequestInitializer httpRequestInitializer = request -> {
            request.getHeaders().setAuthorization("Bearer " + accessToken);
        };

        return new Drive.Builder(httpTransport, JSON_FACTORY, httpRequestInitializer)
                .setApplicationName("MyMusicWeb")
                .build();
    }

    private static final String APP_ROOT_NAME = "webMyMusicStorage";
    private static final String SONGS_FOLDER_NAME = "Songs";
    private static final String PLAYLIST_FOLDER_NAME = "PlayList";

    public String uploadMusicFile(Path filePath, String author, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);

        // 1. Ensure Root -> Songs structure exists
        String appRootId = getOrCreateFolder(driveService, "root", APP_ROOT_NAME);
        String songsRootId = getOrCreateFolder(driveService, appRootId, SONGS_FOLDER_NAME);

        // 2. Get or Create Author folder inside Songs
        String authorFolderId = getOrCreateFolder(driveService, songsRootId, author);

        File fileMetadata = new File();
        fileMetadata.setName(filePath.getFileName().toString());
        fileMetadata.setMimeType("audio/mpeg");
        fileMetadata.setParents(Collections.singletonList(authorFolderId));

        java.io.File filePathIo = filePath.toFile();
        InputStreamContent mediaContent = new InputStreamContent("audio/mpeg",
                new FileInputStream(filePathIo));

        File file = driveService.files().create(fileMetadata, mediaContent)
                .setFields("id")
                .execute();
        
        // 清除相关缓存，因为添加了新歌曲
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.AUTHOR_SONGS_CACHE_KEY_PREFIX, author);
        cacheService.clearSpecificCache(userId, CacheService.AUTHORS_CACHE_KEY, "");
        
        return file.getId();
    }

    private String getOrCreateFolder(Drive driveService, String parentId, String folderName) throws IOException {
        String sanitizedFolderName = sanitizeQueryParameter(folderName);
        String query = String.format("name = '%s' and mimeType = 'application/vnd.google-apps.folder' and '%s' in parents and trashed = false",
                sanitizedFolderName, parentId);
        
        com.google.api.services.drive.model.FileList result = driveService.files().list()
                .setQ(query)
                .setSpaces("drive")
                .setFields("files(id, name)")
                .execute();

        if (!result.getFiles().isEmpty()) {
            return result.getFiles().get(0).getId();
        }

        File folderMetadata = new File();
        folderMetadata.setName(folderName);
        folderMetadata.setMimeType("application/vnd.google-apps.folder");
        if (!"root".equals(parentId)) {
            folderMetadata.setParents(Collections.singletonList(parentId));
        }

        File folder = driveService.files().create(folderMetadata)
                .setFields("id")
                .execute();
        return folder.getId();
    }

    public List<File> listAuthors(Authentication authentication) throws IOException, GeneralSecurityException {
        String userId = getUserId(authentication);
        String cacheKey = cacheService.generateCacheKey(userId, CacheService.AUTHORS_CACHE_KEY, "");
        
        // 先尝试从缓存获取
        List<File> cachedAuthors = cacheService.getFromCache(cacheKey);
        if (cachedAuthors != null) {
            return cachedAuthors;
        }
        
        Drive driveService = getDriveService(authentication);
        
        // Use the standard logic to get or create the folder structure
        String appRootId = getOrCreateFolder(driveService, "root", APP_ROOT_NAME);
        String songsRootId = getOrCreateFolder(driveService, appRootId, SONGS_FOLDER_NAME);
        
        // List all folders in the Songs directory
        String query = String.format("mimeType = 'application/vnd.google-apps.folder' and '%s' in parents and trashed = false", songsRootId);
        List<File> authors = driveService.files().list()
                .setQ(query)
                .setFields("files(id, name)")
                .execute()
                .getFiles();
        
        // 将结果存入缓存
        cacheService.putToCache(cacheKey, authors);
        
        return authors;
    }

    public List<File> listPlaylists(Authentication authentication) throws IOException, GeneralSecurityException {
        String userId = getUserId(authentication);
        String cacheKey = cacheService.generateCacheKey(userId, CacheService.PLAYLISTS_CACHE_KEY, "");
        
        // 先尝试从缓存获取
        List<File> cachedPlaylists = cacheService.getFromCache(cacheKey);
        if (cachedPlaylists != null) {
            return cachedPlaylists;
        }
        
        Drive driveService = getDriveService(authentication);
        String appRootId = getOrCreateFolder(driveService, "root", APP_ROOT_NAME);
        String playlistsRootId = getOrCreateFolder(driveService, appRootId, PLAYLIST_FOLDER_NAME);

        // List all playlist files (not folders)
        String query = String.format("'%s' in parents and trashed = false and mimeType != 'application/vnd.google-apps.folder'", playlistsRootId);
        List<File> playlists = driveService.files().list()
                .setQ(query)
                .setFields("files(id, name)")
                .execute()
                .getFiles();
        
        // 将结果存入缓存
        cacheService.putToCache(cacheKey, playlists);
        
        return playlists;
    }

    public List<File> listSongsByAuthor(String authorName, Authentication authentication) throws IOException, GeneralSecurityException {
        String userId = getUserId(authentication);
        String cacheKey = cacheService.generateCacheKey(userId, CacheService.AUTHOR_SONGS_CACHE_KEY_PREFIX, authorName);
        
        // 先尝试从缓存获取
        List<File> cachedSongs = cacheService.getFromCache(cacheKey);
        if (cachedSongs != null) {
            return cachedSongs;
        }
        
        Drive driveService = getDriveService(authentication);
        
        // Get the author folder ID by name
        String appRootId = getOrCreateFolder(driveService, "root", APP_ROOT_NAME);
        String songsRootId = getOrCreateFolder(driveService, appRootId, SONGS_FOLDER_NAME);
        
        // Validate authorName to prevent injection attacks
        if (authorName == null || authorName.trim().isEmpty()) {
            return Collections.emptyList();
        }
        
        String sanitizedAuthorName = sanitizeQueryParameter(authorName);
        String folderQuery = String.format("name = '%s' and mimeType = 'application/vnd.google-apps.folder' and '%s' in parents and trashed = false",
                sanitizedAuthorName, songsRootId);
        List<File> authorFolders = driveService.files().list()
                .setQ(folderQuery)
                .setFields("files(id, name)")
                .execute()
                .getFiles();
        
        List<File> songs;
        if (authorFolders.isEmpty()) {
            // If the author folder doesn't exist, return empty list
            songs = Collections.emptyList();
        } else {
            String authorFolderId = authorFolders.get(0).getId();
            String songQuery = String.format("'%s' in parents and trashed = false and mimeType != 'application/vnd.google-apps.folder'", authorFolderId);
            songs = driveService.files().list()
                    .setQ(songQuery)
                    .setFields("files(id, name, size, modifiedTime)") // Added more fields for better info
                    .execute()
                    .getFiles();
        }
        
        // 将结果存入缓存
        cacheService.putToCache(cacheKey, songs);
        
        return songs;
    }

    public List<File> listSongsByPlaylist(String playlistFileId, Authentication authentication) throws IOException, GeneralSecurityException {
        String userId = getUserId(authentication);
        String cacheKey = cacheService.generateCacheKey(userId, CacheService.PLAYLIST_SONGS_CACHE_KEY_PREFIX, playlistFileId);
        
        // 先尝试从缓存获取
        List<File> cachedSongs = cacheService.getFromCache(cacheKey);
        if (cachedSongs != null) {
            return cachedSongs;
        }
        
        Drive driveService = getDriveService(authentication);
        
        // Download playlist content (it's a text file with song IDs)
        java.io.ByteArrayOutputStream outputStream = new java.io.ByteArrayOutputStream();
        driveService.files().get(playlistFileId)
                .executeMediaAndDownloadTo(outputStream);
        
        String content = outputStream.toString("UTF-8");
        String[] songIds = content.split("\n");
        
        List<File> songs = new java.util.ArrayList<>();
        for (String songId : songIds) {
            String trimmedId = songId.trim();
            // Skip empty lines and comment lines
            if (trimmedId.isEmpty() || trimmedId.startsWith("#")) {
                continue;
            }
            try {
                File song = driveService.files().get(trimmedId)
                        .setFields("id, name")
                        .execute();
                songs.add(song);
            } catch (Exception e) {
                // Song might have been deleted, skip it
            }
        }
        
        // 将结果存入缓存
        cacheService.putToCache(cacheKey, songs);
        
        return songs;
    }

    public void createPlaylist(String playlistName, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        String appRootId = getOrCreateFolder(driveService, "root", APP_ROOT_NAME);
        String playlistsRootId = getOrCreateFolder(driveService, appRootId, PLAYLIST_FOLDER_NAME);

        // Create a simple text file with initial content
        File fileMetadata = new File();
        fileMetadata.setName(playlistName + ".txt");
        fileMetadata.setParents(Collections.singletonList(playlistsRootId));

        // Use ByteArrayContent with explicit charset
        byte[] contentBytes = "# Playlist\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        ByteArrayContent content = new ByteArrayContent("text/plain; charset=utf-8", contentBytes);
        
        driveService.files().create(fileMetadata, content)
                .setFields("id, name")
                .execute();
        
        // 清除播放列表缓存，因为添加了新播放列表
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.PLAYLISTS_CACHE_KEY, "");
    }

    public void createAuthor(String authorName, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        String appRootId = getOrCreateFolder(driveService, "root", APP_ROOT_NAME);
        String songsRootId = getOrCreateFolder(driveService, appRootId, SONGS_FOLDER_NAME);
        
        // Create author folder
        getOrCreateFolder(driveService, songsRootId, authorName);
        
        // 清除作者缓存，因为添加了新作者
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.AUTHORS_CACHE_KEY, "");
    }

    public void deleteAuthor(String authorId, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        driveService.files().delete(authorId).execute();
        
        // 清除作者缓存，因为删除了作者
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.AUTHORS_CACHE_KEY, "");
    }

    public void renameAuthor(String authorId, String newName, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        File fileMetadata = new File();
        fileMetadata.setName(newName);
        driveService.files().update(authorId, fileMetadata).execute();
        
        // 清除作者缓存，因为重命名了作者
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.AUTHORS_CACHE_KEY, "");
    }

    public void deletePlaylist(String playlistId, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        driveService.files().delete(playlistId).execute();
        
        // 清除播放列表缓存，因为删除了播放列表
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.PLAYLISTS_CACHE_KEY, "");
        cacheService.clearSpecificCache(userId, CacheService.PLAYLIST_SONGS_CACHE_KEY_PREFIX, playlistId);
    }

    public void renamePlaylist(String playlistId, String newName, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        File fileMetadata = new File();
        fileMetadata.setName(newName);
        driveService.files().update(playlistId, fileMetadata).execute();
        
        // 清除播放列表缓存，因为重命名了播放列表
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.PLAYLISTS_CACHE_KEY, "");
        cacheService.clearSpecificCache(userId, CacheService.PLAYLIST_SONGS_CACHE_KEY_PREFIX, playlistId);
    }

    public void addSongToPlaylist(String playlistFileId, String songId, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        
        // Download current playlist content
        java.io.ByteArrayOutputStream outputStream = new java.io.ByteArrayOutputStream();
        driveService.files().get(playlistFileId)
                .executeMediaAndDownloadTo(outputStream);
        
        String content = outputStream.toString("UTF-8");
        String newContent = content + (content.isEmpty() ? "" : "\n") + songId;
        
        // Upload updated content
        File fileMetadata = new File();
        ByteArrayContent mediaContent = new ByteArrayContent("text/plain", newContent.getBytes("UTF-8"));
        driveService.files().update(playlistFileId, fileMetadata, mediaContent)
                .execute();
        
        // 清除该播放列表的歌曲缓存，因为添加了新歌曲
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.PLAYLIST_SONGS_CACHE_KEY_PREFIX, playlistFileId);
    }

    public List<File> searchFolderByName(String folderName, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        String sanitizedFolderName = sanitizeQueryParameter(folderName);
        String query = String.format("name = '%s' and mimeType = 'application/vnd.google-apps.folder' and trashed = false", sanitizedFolderName);
        List<File> results = driveService.files().list()
                .setQ(query)
                .setFields("files(id, name, parents)")
                .execute()
                .getFiles();
            
        return results;
    }
    
    /**
     * Sanitize query parameters to prevent injection attacks in Google Drive API queries
     * @param input The input string to sanitize
     * @return Sanitized string safe for use in queries
     */
    private String sanitizeQueryParameter(String input) {
        if (input == null) {
            return "";
        }
        // Escape single quotes which are used to delimit strings in Google Drive API queries
        return input.replace("'", "\\'");
    }

    public InputStream downloadSongAsStream(String fileId, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        return driveService.files().get(fileId).executeMediaAsInputStream();
    }
    
    public void removeSongFromAuthor(String songId, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        driveService.files().delete(songId).execute();
        
        // 清除相关作者的歌曲缓存，因为删除了歌曲
        String userId = getUserId(authentication);
        // 注意：这里我们不知道歌曲属于哪个作者，因此清除所有作者歌曲缓存
        // 实际情况下，可以通过查询文件的父文件夹来确定作者
        cacheService.clearUserCache(userId);
    }
    
    public void removeSongFromPlaylist(String playlistFileId, String songIdToRemove, Authentication authentication) throws IOException, GeneralSecurityException {
        Drive driveService = getDriveService(authentication);
        
        // Download current playlist content
        java.io.ByteArrayOutputStream outputStream = new java.io.ByteArrayOutputStream();
        driveService.files().get(playlistFileId)
                .executeMediaAndDownloadTo(outputStream);
        
        String content = outputStream.toString("UTF-8");
        String[] lines = content.split("\n");
        StringBuilder newContent = new StringBuilder();
        
        for (String line : lines) {
            String trimmedLine = line.trim();
            // Skip empty lines and comment lines
            if (trimmedLine.isEmpty() || trimmedLine.startsWith("#")) {
                newContent.append(line).append("\n");
                continue;
            }
            // If this line contains the song ID to remove, skip it
            if (!trimmedLine.equals(songIdToRemove)) {
                newContent.append(line).append("\n");
            }
        }
        
        // Remove trailing newline if present
        String finalContent = newContent.toString();
        if (finalContent.endsWith("\n")) {
            finalContent = finalContent.substring(0, finalContent.length() - 1);
        }
        
        // Ensure we don't have an empty content that would remove all comments too
        if (finalContent.trim().isEmpty()) {
            // If content is empty after removing songs, preserve at least the header
            finalContent = "# Playlist";
        }
        
        // Upload updated content
        File fileMetadata = new File();
        ByteArrayContent mediaContent = new ByteArrayContent("text/plain", finalContent.getBytes("UTF-8"));
        driveService.files().update(playlistFileId, fileMetadata, mediaContent)
                .execute();
        
        // 清除该播放列表的歌曲缓存，因为删除了歌曲
        String userId = getUserId(authentication);
        cacheService.clearSpecificCache(userId, CacheService.PLAYLIST_SONGS_CACHE_KEY_PREFIX, playlistFileId);
    }
}