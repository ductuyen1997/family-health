package com.familyhealth.health;

import com.familyhealth.security.InternalJwtInterceptor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;

@SpringBootApplication
public class HealthRecordServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(HealthRecordServiceApplication.class, args);
    }

    /** Calls member-service (through Eureka), forwarding the caller's account token. */
    @Bean
    @LoadBalanced
    RestClient.Builder loadBalancedRestClientBuilder(InternalJwtInterceptor internalJwt) {
        return RestClient.builder().requestInterceptor(internalJwt);
    }
}
