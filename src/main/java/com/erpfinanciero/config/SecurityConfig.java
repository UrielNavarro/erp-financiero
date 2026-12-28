package com.erpfinanciero.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;

/**
 * Autenticación y autorización de la aplicación.
 *
 * <p>Frontend y API se sirven desde el mismo origen y la identidad se mantiene en una sesión HTTP
 * (cookie {@code JSESSIONID}), por lo que no se configura CORS.</p>
 *
 * <p>Limitación conocida: la protección CSRF está deshabilitada. Al autenticarse por cookie de
 * sesión, conviene habilitarla antes de exponer la aplicación fuera de un entorno local.</p>
 *
 * <p>No se manejan roles: solo se distingue entre usuario autenticado y anónimo.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * Define las reglas de acceso de cada petición HTTP.
     *
     * <ul>
     *   <li>Son públicos el inicio y cierre de sesión y los recursos estáticos de la pantalla de acceso.</li>
     *   <li>El resto de rutas exige una sesión activa.</li>
     *   <li>Sin sesión, las peticiones a {@code /api/**} y {@code /html/**} reciben 403 para que
     *       {@code api.js} redirija al login; una navegación directa del navegador se redirige a
     *       {@code /} en lugar de mostrar una página de error.</li>
     * </ul>
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        Http403ForbiddenEntryPoint respuesta403 = new Http403ForbiddenEntryPoint();

        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.disable())

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/api/auth/logout").permitAll()
                        .requestMatchers("/", "/index.html", "/css/**", "/js/**").permitAll()
                        .anyRequest().authenticated()
                )

                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            String uri = request.getRequestURI();
                            if (uri.startsWith("/api/") || uri.startsWith("/html/")) {
                                respuesta403.commence(request, response, authException);
                            } else {
                                response.sendRedirect("/");
                            }
                        })
                );

        return http.build();
    }

    /**
     * Codificador de contraseñas. BCrypt aplica un hash de una sola vía con sal aleatoria, de modo
     * que las contraseñas no se almacenan ni pueden recuperarse en texto plano.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Expone el {@link AuthenticationManager} para que {@code AuthService} valide credenciales de
     * forma programática.
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
