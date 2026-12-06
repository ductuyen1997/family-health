package com.familyhealth.web;

import com.familyhealth.security.InternalJwtInterceptor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;

@SpringBootApplication
public class WebAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(WebAppApplication.class, args);
    }

    @Bean
    @LoadBalanced
    RestClient.Builder loadBalancedRestClientBuilder(InternalJwtInterceptor internalJwt) {
        // Every call to another service carries an internal JWT
        return RestClient.builder().requestInterceptor(internalJwt);
    }
}
