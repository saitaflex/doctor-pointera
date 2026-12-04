package com.doctorpointera;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DoctorPointeraApplication {
    public static void main(String[] args) {
        SpringApplication.run(DoctorPointeraApplication.class, args);
    }
}
