package com.example.mymusicweb.service;

import com.google.api.services.drive.model.File;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class CacheService {
    
    // 缓存结构：key格式为 "userId:type:name"，例如 "user123:authors:", "user123:playlist:playlist1", "user123:author:author1"
    private final ConcurrentMap<String, List<File>> cache = new ConcurrentHashMap<>();
    
    // 缓存键的常量
    public static final String AUTHORS_CACHE_KEY = "authors:";
    public static final String PLAYLISTS_CACHE_KEY = "playlists:";
    public static final String AUTHOR_SONGS_CACHE_KEY_PREFIX = "author:";
    public static final String PLAYLIST_SONGS_CACHE_KEY_PREFIX = "playlist:";
    
    /**
     * 生成缓存键
     * @param userId 用户ID
     * @param type 类型 (authors:, playlists:, author:, playlist:)
     * @param name 名称 (对于特定作者或播放列表)
     * @return 缓存键
     */
    public String generateCacheKey(String userId, String type, String name) {
        if (name == null || name.isEmpty()) {
            return userId + ":" + type;
        } else {
            return userId + ":" + type + name;
        }
    }
    
    /**
     * 从缓存中获取数据
     * @param key 缓存键
     * @return 缓存的文件列表，如果不存在则返回null
     */
    public List<File> getFromCache(String key) {
        return cache.get(key);
    }
    
    /**
     * 将数据放入缓存
     * @param key 缓存键
     * @param value 要缓存的文件列表
     */
    public void putToCache(String key, List<File> value) {
        cache.put(key, value);
    }
    
    /**
     * 从缓存中删除数据
     * @param key 缓存键
     */
    public void removeFromCache(String key) {
        cache.remove(key);
    }
    
    /**
     * 根据用户ID清除缓存
     * @param userId 用户ID
     */
    public void clearUserCache(String userId) {
        cache.keySet().removeIf(key -> key.startsWith(userId + ":"));
    }
    
    /**
     * 清除特定类型的缓存（如特定作者或播放列表的歌曲）
     * @param userId 用户ID
     * @param type 类型
     * @param name 名称
     */
    public void clearSpecificCache(String userId, String type, String name) {
        String key = generateCacheKey(userId, type, name);
        cache.remove(key);
    }
    
    /**
     * 清除所有缓存
     */
    public void clearAllCache() {
        cache.clear();
    }
}