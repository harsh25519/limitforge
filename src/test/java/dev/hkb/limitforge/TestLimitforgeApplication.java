package dev.hkb.limitforge;

import org.springframework.boot.SpringApplication;

public class TestLimitforgeApplication {

	public static void main(String[] args) {
		SpringApplication.from(LimitforgeApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
