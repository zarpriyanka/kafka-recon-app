package com.priyanka.recon.service.security;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Who can call what:
 *   anyone   -> /actuator/health (Kubernetes needs it without a login)
 *   ANALYST  -> read breaks and stats
 *   ADMIN    -> everything an analyst can do, plus resolve breaks
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        // Let Spring's own error page through, so a 404 stays a 404
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/breaks", "/stats").hasRole("ANALYST")
                        .requestMatchers(HttpMethod.POST, "/breaks/*/resolve").hasRole("ADMIN")
                        // Anything not listed above is blocked, including endpoints added later
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                // Every request carries its own credentials, so no session is kept
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .build();
    }

    @Bean
    public UserDetailsService users(PasswordEncoder encoder,
                                    @Value("${recon.security.analyst-password}") String analystPassword,
                                    @Value("${recon.security.admin-password}") String adminPassword) {
        return new InMemoryUserDetailsManager(
                User.withUsername("analyst")
                        .password(encoder.encode(analystPassword))
                        .roles("ANALYST")
                        .build(),
                User.withUsername("admin")
                        .password(encoder.encode(adminPassword))
                        .roles("ANALYST", "ADMIN")
                        .build());
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
