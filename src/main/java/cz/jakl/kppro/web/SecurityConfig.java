package cz.jakl.kppro.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;

/**
 * Jednoduché přihlášení se dvěma účty (O9): {@code admin} a {@code sklad}, bez rozlišení oprávnění.
 * Hesla jen z proměnných prostředí; bez nich aplikace nenaběhne.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/css/**", "/favicon.ico", "/error").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/", true).permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout").permitAll());
        return http.build();
    }

    /** Nulový znak v hodnotě parametru neumí PostgreSQL uložit — odmítnout rovnou (400), ne až v DB (500). */
    @Bean
    HttpFirewall httpFirewall() {
        StrictHttpFirewall firewall = new StrictHttpFirewall();
        firewall.setAllowedParameterValues(value -> value.indexOf('\0') < 0);
        return firewall;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService users(PasswordEncoder encoder,
                             @Value("${app.security.admin-password}") String adminPassword,
                             @Value("${app.security.warehouse-password}") String warehousePassword) {
        return new InMemoryUserDetailsManager(
                User.withUsername("admin").password(encoder.encode(required(adminPassword, "APP_ADMIN_PASSWORD")))
                        .roles("USER").build(),
                User.withUsername("sklad").password(encoder.encode(required(warehousePassword, "APP_WAREHOUSE_PASSWORD")))
                        .roles("USER").build());
    }

    private static String required(String value, String variable) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Chybí proměnná prostředí " + variable + " (viz .env.example).");
        }
        return value;
    }
}
