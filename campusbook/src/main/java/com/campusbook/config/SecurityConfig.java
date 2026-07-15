package com.campusbook.config;

import com.campusbook.security.JwtAuthEntryPoint;
import com.campusbook.security.JwtAuthFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Stateless JWT security.
 *
 * <p>URL rules below are the coarse gate. Ownership rules that a URL can't express
 * ("a student may only cancel their own booking") live in the service layer.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final JwtAuthEntryPoint entryPoint;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, JwtAuthEntryPoint entryPoint) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.entryPoint = entryPoint;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(c -> c.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint))
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))   // H2 console renders in a frame
            .authorizeHttpRequests(auth -> auth
                // --- public ---
                .requestMatchers("/api/auth/login", "/api/auth/register").permitAll()
                .requestMatchers("/", "/index.html", "/css/**", "/js/**", "/assets/**",
                                 "/favicon.ico", "/h2-console/**").permitAll()

                // --- rooms ---
                .requestMatchers(HttpMethod.GET, "/api/rooms/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/rooms/*/timetable").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/rooms").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/rooms/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/rooms/**").hasRole("ADMIN")

                // --- bookings ---
                .requestMatchers(HttpMethod.POST, "/api/bookings").hasRole("STUDENT")
                .requestMatchers("/api/bookings/mine").hasRole("STUDENT")
                .requestMatchers("/api/bookings/*/cancel").hasRole("STUDENT")
                .requestMatchers("/api/bookings/pending/mentor").hasRole("MENTOR")
                .requestMatchers("/api/bookings/*/mentor-decision").hasRole("MENTOR")
                .requestMatchers("/api/bookings/pending/admin").hasRole("ADMIN")
                .requestMatchers("/api/bookings/*/admin-decision").hasRole("ADMIN")
                .requestMatchers("/api/bookings/stats").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/bookings").hasAnyRole("MENTOR", "ADMIN")

                .anyRequest().authenticated())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
