package com.stardust.assistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AiChiefOfStaffApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiChiefOfStaffApplication.class, args);
    }
}
