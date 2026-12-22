package com.hnnu.thesiseval;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ThesisEvalApplication {
    public static void main(String[] args) {
        SpringApplication.run(ThesisEvalApplication.class, args);
    }
}