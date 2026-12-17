package peluqueria.seguridad;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Seguridad REST sin sesión: públicos /api/health, login, registro y GET /api/servicios.
 * El filtro JWT valida el Bearer y las rutas por rol usan @PreAuthorize.
 */
@Configuration
@EnableWebSecurity
public class ConfiguracionSeguridad {

    private static final Logger log = LoggerFactory.getLogger(ConfiguracionSeguridad.class);

    private final FiltroAutenticacionJwt filtroJwt;

    public ConfiguracionSeguridad(FiltroAutenticacionJwt filtroJwt) {
        this.filtroJwt = filtroJwt;
    }

    // 12 rondas de BCrypt: encarece los ataques de diccionario y no se nota al iniciar sesión.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
            @Value("${app.basic-auth:false}") boolean basicAuth,
            Environment environment) throws Exception {
        // HTTP Basic SOLO para pruebas locales sin frontend ni login. Por defecto está apagado.
        if (basicAuth) {
            boolean perfilProduccion = Arrays.stream(environment.getActiveProfiles())
                    .anyMatch(perfil -> perfil.toLowerCase(Locale.ROOT).contains("prod"));
            if (perfilProduccion) {
                throw new IllegalStateException(
                        "HTTP Basic no puede habilitarse con un perfil de producción.");
            }
            log.warn("HTTP Basic habilitado para pruebas locales. No usar en producción.");
            http.httpBasic(Customizer.withDefaults());
        } else {
            http.httpBasic(AbstractHttpConfigurer::disable);
        }

        http
            .cors(Customizer.withDefaults())
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/health").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/registro").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/servicios").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/servicios/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/servicios/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/servicios/**", "/api/citas/disponibilidad").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/configuracion").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/produccion/**",
                        "/api/citas/pendientes-verificacion").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/citas/*/verificar").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/citas/*/cancelar").hasAnyRole("ADMIN", "PERSONAL")
                .requestMatchers(HttpMethod.DELETE, "/api/personal/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .addFilterBefore(filtroJwt, UsernamePasswordAuthenticationFilter.class)
            .headers(headers -> headers
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(31536000))
                .referrerPolicy(referrer -> referrer
                    .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                    "camera=(), microphone=(), geolocation=(), payment=()")))
            .exceptionHandling(handling -> handling
                .authenticationEntryPoint((request, response, exception) ->
                    responderJson(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                        "Inicia sesión para continuar."))
                .accessDeniedHandler((request, response, exception) ->
                    responderJson(response, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN",
                        "No tienes permisos para realizar esta acción.")));
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${app.frontend-url}") String frontendUrl) {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origenes = new ArrayList<>();
        for (String origen : Arrays.asList(frontendUrl.split(","))) {
            String limpio = origen.trim();
            if (!limpio.isEmpty()) {
                origenes.add(limpio);
            }
        }
        origenes.add("http://localhost:5173");
        origenes.add("http://127.0.0.1:5173");
        config.setAllowedOrigins(origenes.stream().distinct().toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    // Los textos son constantes del código (sin datos del usuario), por eso es seguro armar el JSON a mano.
    private static void responderJson(HttpServletResponse response, int status, String codigo, String mensaje)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"" + codigo + "\",\"message\":\"" + mensaje + "\"}");
    }
}
