package com.bryan.portafolioBackend.config;

import com.bryan.portafolioBackend.model.AdminUser;
import com.bryan.portafolioBackend.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DevDataSeeder {

    @Profile("dev")
    @Bean
    CommandLineRunner seedDevData(UserRepository userRepository,
                                  PasswordEncoder passwordEncoder) {
        return args -> {
            if (userRepository.count() == 0) {
                AdminUser admin = new AdminUser();
                admin.setEmail("bryan@admin.com");
                admin.setPassword(passwordEncoder.encode("admin123"));
                userRepository.save(admin);
                System.out.println("[DEV] Usuario administrador creado con exito!");
            }
        };
    }
}