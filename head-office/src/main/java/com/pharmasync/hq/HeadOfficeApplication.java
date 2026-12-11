package com.pharmasync.hq;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class HeadOfficeApplication {

    public static void main(String[] args) {
        SpringApplication.run(HeadOfficeApplication.class, args);
    }
}
