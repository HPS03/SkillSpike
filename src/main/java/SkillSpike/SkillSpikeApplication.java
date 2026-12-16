package SkillSpike;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableCaching
public class SkillSpikeApplication {

	public static void main(String[] args) {
		SpringApplication.run(SkillSpikeApplication.class, args);
	}

}
