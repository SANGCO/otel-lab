package com.example.otellab;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

@Component
public class DataLoader {

    @Bean
    public CommandLineRunner loadData(CustomerRepository repository) {
        return args -> {
            repository.save(new Customer("Alice", "010-1234-5678"));
            repository.save(new Customer("Bob", "010-9876-5432"));
        };
    }
}
