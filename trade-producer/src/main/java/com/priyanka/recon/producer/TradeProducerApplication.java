package com.priyanka.recon.producer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TradeProducerApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeProducerApplication.class, args);
    }
}
