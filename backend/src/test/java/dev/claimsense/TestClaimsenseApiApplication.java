package dev.claimsense;

import org.springframework.boot.SpringApplication;

public class TestClaimsenseApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(ClaimsenseApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
