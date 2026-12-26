package com.sailaja.mobiles.config;

import jakarta.servlet.DispatcherType;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http.authorizeHttpRequests(auth -> auth

            .dispatcherTypeMatchers(
                    DispatcherType.ERROR
            ).permitAll()

            // Public customer website and APIs
            .requestMatchers(HttpMethod.GET,
                    "/",
                    "/index.html",
                    "/products.html",
                    "/offers.html",
                    "/giveaways.html",
                    "/finance.html",
                    "/reviews.html",
                    "/contact.html",
                    "/saved-items.html",
                    "/page-navigation.css",
                    "/page-navigation.js",
                    "/style.css",
                    "/script.js",
                    "/catalogue-local.js",
                    "/data/products.json",
                "/giveaways-public.js",
                "/giveaway.html",
                "/giveaway-entry.js",
                "/giveaway-entry.css",
                "/giveaway-verify.html",
                "/giveaway-verify.js",
                "/api/giveaway-entries/campaign",
                "/api/instagram/webhook",
                "/IMAGES/**",
                "/favicon.ico",
                    "/storefront-config.js",
                    "/policies.html",
                    "/robots.txt",
                "/api/storefront-config",
                    "/api/products",
                "/api/products/*",
                "/api/giveaways",
                "/api/health",
                "/services.html", "/store-services.css", "/store-services.js",
                "/api/store-services/finder", "/api/store-services/brands",
                "/customer-tools.html", "/customer-tools.css", "/customer-tools.js",
                "/api/customer-tools/catalogue", "/api/customer-tools/wishlist",
                "/api/customer-tools/accessories", "/api/customer-tools/exchange-values"
            ).permitAll()

            // Anonymous JSON-only registration. Origin is checked inside the controller.
            .requestMatchers(HttpMethod.POST, "/api/giveaway-entries",
                "/api/giveaway-entries/verify", "/api/giveaway-entries/resend",
                "/api/giveaway-entries/invitation", "/api/instagram/webhook",
                "/api/store-services/requests", "/api/customer-tools/track").permitAll()

            // Protected admin pages and APIs
            .requestMatchers(
                "/admin",
                "/admin/**",
                "/api/admin/**",
                "/api/database-check",
                "/api/database/**"
            ).hasRole("ADMIN")

            // Deny other requests
            .anyRequest().denyAll()
        );

        // Admin login
        http.formLogin(form -> form
            .loginPage("/login")
            .loginProcessingUrl("/login")
            .failureUrl("/login?error")
            .defaultSuccessUrl("/admin/index.html", false)
            .permitAll()
        );

        // Admin logout
        http.logout(logout -> logout
            .logoutSuccessUrl("/")
            .permitAll()
        );

        // Ignore CSRF ONLY for the six origin-checked public POSTs and the HMAC-authenticated Meta webhook.
        // Admin and every other state-changing route retain CSRF protection.
        http.csrf(csrf -> csrf.ignoringRequestMatchers(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/customer-tools/track"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/store-services/requests"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/giveaway-entries"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/giveaway-entries/invitation"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/giveaway-entries/verify"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/giveaway-entries/resend"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/instagram/webhook")
        ));
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public UserDetailsService userDetailsService(
            @Value("${ADMIN_PASSWORD}") String adminPassword,
            PasswordEncoder encoder) {

        if (adminPassword.length() < 16 ||
            adminPassword.getBytes(
                StandardCharsets.UTF_8
            ).length > 72) {

            throw new IllegalArgumentException(
                "ADMIN_PASSWORD must contain at least 16 characters "
                + "and be at most 72 UTF-8 bytes"
            );
        }

        UserDetails admin = User.builder()
            .username("admin")
            .password(encoder.encode(adminPassword))
            .roles("ADMIN")
            .build();

        return new InMemoryUserDetailsManager(admin);
    }
}
