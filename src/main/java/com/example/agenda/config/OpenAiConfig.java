package com.example.agenda.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;

@Configuration
public class OpenAiConfig {

    @Bean
    public ChatModel chatModel(@Value("${app.ia.api-key:}") String apiKey,
            @Value("${app.ia.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${app.ia.modelo:gpt-4o-mini}") String modelo,
            @Value("${app.ia.timeout-segundos:30}") long timeoutSegundos) {
        return OpenAiChatModel.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey.isBlank() ? "nao-configurada" : apiKey)
                .modelName(modelo)
                .temperature(0.2)
                .timeout(Duration.ofSeconds(timeoutSegundos))
                .maxRetries(1)
                .build();
    }
}
