package com.imzako.wuwa;

import org.springframework.boot.SpringApplication;

public class TestWuwaServerApplication {

    public static void main(String[] args) {
        SpringApplication.from(WuwaServerApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
