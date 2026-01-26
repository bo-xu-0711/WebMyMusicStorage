package com.example.mymusicweb.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@RestController
public class HealthController {

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String response = String.format("{\"status\":\"UP\",\"timestamp\":\"%s\",\"component\":\"MyMusicWeb\"}", timestamp);
        return ResponseEntity.ok(response);
    }
}