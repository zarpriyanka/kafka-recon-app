package com.priyanka.recon.service.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Creates the recon-breaks output topic on startup if it doesn't exist. */
@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic breaksTopic(@Value("${recon.topics.breaks}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
