package com.case_api.llm;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(GeminiLlmProperties.class)
public class GeminiLlmConfig {

	@Bean
	GeminiApiKey geminiApiKey() {
		return GeminiApiKey.fromEnvironment();
	}
}
