package com.ocpi.cpo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CpoSimulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(CpoSimulatorApplication.class, args);
    }
}
