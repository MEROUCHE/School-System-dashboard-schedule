package com.smug.school;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.Arrays;

@SpringBootApplication
public class SchoolApplication {

	public static void main(String[] args) {
		SpringApplication application = new SpringApplication(SchoolApplication.class);
		if (Arrays.asList(args).contains("--reset-admin-password")) {
			application.setWebApplicationType(WebApplicationType.NONE);
		}
		application.run(args);
	}

}
