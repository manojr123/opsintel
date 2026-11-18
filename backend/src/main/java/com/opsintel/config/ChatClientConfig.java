package com.opsintel.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ChatClient.Builder is provided by Spring AI autoconfig:
 * - default profile → Ollama
 * - aws profile → Bedrock Converse (see application-aws.properties)
 */
@Configuration
public class ChatClientConfig {

    @Bean
    ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }
}
