package com.example.otellab;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerRepository customerRepository;

    public CustomerController(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @GetMapping
    public List<Customer> getCustomersByPhoneAndName(
            @RequestParam String phone,
            @RequestParam String name) {
        
        // This will trigger a DB query matching both phone and name.
        // OTel JDBC instrumentation will catch these query parameters.
        // We expect phone to be redacted and name to remain as plain text.
        return customerRepository.findByPhoneAndName(phone, name);
    }
}
