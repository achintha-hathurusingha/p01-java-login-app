package com.devops.store;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class ModernStoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(ModernStoreApplication.class, args);
    }
}
