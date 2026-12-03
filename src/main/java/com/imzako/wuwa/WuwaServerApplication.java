package com.imzako.wuwa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class WuwaServerApplication {

    public static void main(String[] args) {
        DotEnvLoader.loadFor(WuwaServerApplication.class);
        SpringApplication.run(WuwaServerApplication.class, args);
    }

}
