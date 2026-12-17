package com.pharmacy.customer.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.customer.dto.CustomerProfileForm;
import com.pharmacy.customer.entity.Customer;
import com.pharmacy.customer.repository.CustomerRepository;

/** Reads and saves the customer's profile and delivery address. */
@Service
public class CustomerProfileService {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;

    public CustomerProfileService(CustomerRepository customerRepository, UserRepository userRepository) {
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CustomerProfileForm load(User user) {
        CustomerProfileForm form = new CustomerProfileForm();
        form.setFullName(user.getFullName());
        form.setPhone(user.getPhone());
        customerRepository.findByUserId(user.getId()).ifPresent(c -> {
            form.setAddressLine(c.getAddressLine());
            form.setCity(c.getCity());
            form.setPostalCode(c.getPostalCode());
            form.setLandmark(c.getLandmark());
        });
        return form;
    }

    @Transactional(readOnly = true)
    public boolean hasAddress(Long userId) {
        return customerRepository.findByUserId(userId).isPresent();
    }

    @Transactional
    public void save(Long userId, CustomerProfileForm form) {
        User user = userRepository.findById(userId).orElseThrow();
        user.setFullName(form.getFullName().trim());
        user.setPhone(form.getPhone().trim());
        userRepository.save(user);

        Customer customer = customerRepository.findByUserId(userId).orElseGet(() -> {
            Customer c = new Customer();
            c.setUser(user);
            return c;
        });
        customer.setAddressLine(form.getAddressLine().trim());
        customer.setCity(form.getCity().trim());
        customer.setPostalCode(form.getPostalCode().trim());
        String landmark = form.getLandmark();
        customer.setLandmark((landmark == null || landmark.isBlank()) ? null : landmark.trim());
        customerRepository.save(customer);
    }
}
