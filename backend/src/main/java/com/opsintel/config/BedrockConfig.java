package com.opsintel.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

@Configuration
@Profile("aws")
public class BedrockConfig {

    @Bean
    BedrockRuntimeClient bedrockRuntimeClient(
            @Value("${opsintel.aws.bedrock-region:${opsintel.aws.region:us-east-1}}") String region) {
        return BedrockRuntimeClient.builder()
                .region(Region.of(region))
                .build();
    }
}
