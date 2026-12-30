package com.travel.config;

import com.travel.util.JwtFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${ALLOWED_ORIGINS:}")
    private String allowedOriginsEnv;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtFilter jwtFilter) throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(auth -> auth

                        
                        .requestMatchers("/api/auth/**", "/error").permitAll()

                        
                        .requestMatchers("/api/audit/logs", "/api/admin/audit").hasRole("ADMIN")
                        .requestMatchers("/api/audit/**", "/api/admin/**", "/admin/**", "/audit/**").hasRole("ADMIN")

                        
                        .requestMatchers("/api/manager/**", "/manager/**").hasRole("MANAGER")
                        .requestMatchers("/api/finance/**", "/finance/**").hasRole("FINANCE")
                        .requestMatchers("/api/employee/**", "/employee/**").hasAnyRole("EMPLOYEE", "ADMIN")
                        .requestMatchers("/file_uploads/**").denyAll()
                        .requestMatchers(HttpMethod.GET, "/api/expenses/*/receipt").hasAnyRole("EMPLOYEE", "MANAGER", "FINANCE", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/itinerary/request/**").hasAnyRole("EMPLOYEE", "MANAGER", "FINANCE", "ADMIN")
                        .requestMatchers("/api/itinerary/add", "/api/itinerary/start/**", "/api/itinerary/complete/**").hasAnyRole("EMPLOYEE", "ADMIN")
                        .requestMatchers("/api/itinerary/**").hasAnyRole("EMPLOYEE", "ADMIN")

                        .anyRequest().authenticated()
                )

                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        String rawOrigins = (allowedOriginsEnv != null && !allowedOriginsEnv.isBlank())
                ? allowedOriginsEnv
                : System.getenv("ALLOWED_ORIGINS");

        List<String> origins = (rawOrigins == null || rawOrigins.isBlank())
                ? List.of()
                : Arrays.stream(rawOrigins.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toList());

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET","POST","PUT","DELETE","OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
