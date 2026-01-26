package com.example.mymusicweb.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/", "/login/**", "/oauth2/**").permitAll()
                .anyRequest().authenticated()
            )
            .oauth2Login(oauth2 -> oauth2
                .defaultSuccessUrl("/")
            )
            .logout(logout -> logout
                .logoutSuccessUrl("/")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
            )
            .rememberMe(rememberMe -> rememberMe
                .userDetailsService(userDetailsService())
                .key("uniqueAndSecret")
                .tokenValiditySeconds(2419200) // 4 weeks
            )
            .csrf(csrf -> csrf.disable()); // Disable CSRF for API endpoints
        return http.build();
    }
    
    @Bean
    public UserDetailsService userDetailsService() {
        // Create a simple user details service for remember-me functionality
        // This is used by remember-me mechanism but doesn't affect OAuth2 login
        InMemoryUserDetailsManager manager = new InMemoryUserDetailsManager();
        manager.createUser(User.withDefaultPasswordEncoder()
            .username("oauth_user")
            .password("password")
            .roles("USER")
            .build());
        return manager;
    }
}
