package com.blyp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BlypBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(BlypBackendApplication.class, args);
	}

}
