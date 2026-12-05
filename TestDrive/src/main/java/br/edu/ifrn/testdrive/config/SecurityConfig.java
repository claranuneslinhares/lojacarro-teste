package br.edu.ifrn.testdrive.config;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.spec.SecretKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    JwtDecoder jwtDecoder(@Value("${app.jwt.secret}") String segredo) {
        byte[] chave = Base64.getDecoder().decode(segredo);

        if (chave.length != 32) {
            throw new IllegalArgumentException(
                    "A chave JWT deve conter 32 bytes em Base64."
            );
        }

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(
                        new SecretKeySpec(chave, "HmacSHA256")
                )
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        OAuth2TokenValidator<Jwt> claimsObrigatorias = jwt -> {
            try {
                if (jwt.getExpiresAt() != null
                        && Long.parseLong(jwt.getSubject()) > 0) {
                    return OAuth2TokenValidatorResult.success();
                }
            } catch (NumberFormatException erro) {
                // O sub deve ser o ID numérico do usuário.
            }

            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error(
                            "invalid_token",
                            "JWT sem ID ou expiração válida.",
                            null
                    )
            );
        };

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer("gerencia-usuarios"),
                claimsObrigatorias
        ));

        return decoder;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Qualifier("corsConfigurationSource")
            CorsConfigurationSource corsSource
    ) throws Exception {
        JwtGrantedAuthoritiesConverter papeis =
                new JwtGrantedAuthoritiesConverter();

        papeis.setAuthoritiesClaimName("papel");
        papeis.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(papeis);

        return http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsSource))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        ))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()

                        .requestMatchers(
                                HttpMethod.GET,
                                "/testdrive/gestao"
                        )
                        .hasRole("GERENTE")

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/testdrive/*/realizar"
                        )
                        .hasRole("GERENTE")

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/testdrive/*/cancelar"
                        )
                        .hasAnyRole("CLIENTE", "GERENTE")

                        .requestMatchers(HttpMethod.POST, "/testdrive")
                        .hasRole("CLIENTE")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/testdrive/meus",
                                "/testdrive/disponiveis"
                        )
                        .hasRole("CLIENTE")

                        .anyRequest().denyAll()
                )
                .oauth2ResourceServer(oauth ->
                        oauth.jwt(jwt ->
                                jwt.jwtAuthenticationConverter(converter)))
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:4200,http://127.0.0.1:4200}")
            String origens
    ) {
        CorsConfiguration cors = new CorsConfiguration();

        cors.setAllowedOrigins(
                Arrays.stream(origens.split(","))
                        .map(String::trim)
                        .filter(valor -> !valor.isEmpty())
                        .toList()
        );

        cors.setAllowCredentials(false);
        cors.setMaxAge(3600L);

        cors.setAllowedMethods(
                List.of("GET", "POST", "PATCH", "OPTIONS")
        );

        cors.setAllowedHeaders(
                List.of("Authorization", "Content-Type")
        );

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}