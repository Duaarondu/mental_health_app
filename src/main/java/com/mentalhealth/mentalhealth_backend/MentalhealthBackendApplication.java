package com.mentalhealth.mentalhealth_backend;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
@SpringBootApplication
@EnableScheduling // nightly clean-up of expired chatbot conversations
public class MentalhealthBackendApplication {
	public static void main(String[] args) {
		SpringApplication.run(MentalhealthBackendApplication.class, args);
	}

}
