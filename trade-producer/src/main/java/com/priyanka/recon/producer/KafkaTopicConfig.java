package com.priyanka.recon.producer;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Creates the topics on startup if they don't exist yet. */
@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic tradesTopic(@Value("${recon.topics.trades}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic settlementsTopic(@Value("${recon.topics.settlements}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
