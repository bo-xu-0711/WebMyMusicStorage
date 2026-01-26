package com.example.mymusicweb;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MyMusicWebApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyMusicWebApplication.class, args);
    }
}
