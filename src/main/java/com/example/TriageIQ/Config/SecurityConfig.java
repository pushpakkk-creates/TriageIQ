
package com.example.TriageIQ.Config;

import com.example.TriageIQ.Security.CustomOAuth2UserService;
import com.example.TriageIQ.Security.JwtFilter;
import com.example.TriageIQ.Security.OAuth2AuthenticationFailureHandler;
import com.example.TriageIQ.Security.OAuth2AuthenticationSuccessHandler;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;

import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;

import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtFilter jwtFilter;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final OAuth2AuthenticationSuccessHandler oAuth2SuccessHandler;
    private final OAuth2AuthenticationFailureHandler oAuth2FailureHandler;
    private final CorsConfigurationSource corsConfigurationSource;

    private final ObjectProvider<ClientRegistrationRepository> clientRegistrationRepository;

    @Value("${app.oauth2.enabled:false}")
    private boolean oauth2Enabled;

    private OAuth2AuthorizationRequestResolver authorizationRequestResolver(
            ClientRegistrationRepository repository) {

        DefaultOAuth2AuthorizationRequestResolver resolver =
                new DefaultOAuth2AuthorizationRequestResolver(
                        repository,
                        "/oauth2/authorization"
                );

        resolver.setAuthorizationRequestCustomizer(customizer ->
                customizer.additionalParameters(parameters ->
                        parameters.put("prompt", "select_account")
                )
        );

        return resolver;
    }

    private AuthenticationEntryPoint jsonAuthEntryPoint() {
        return (request, response, authException) -> {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");

            response.getWriter().write(
                    "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Authentication required. Provide a valid Bearer token.\"}"
            );
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            DaoAuthenticationProvider authenticationProvider
    ) throws Exception {

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm ->
                        sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(ex -> ex
                        .defaultAuthenticationEntryPointFor(
                                jsonAuthEntryPoint(),
                                AnyRequestMatcher.INSTANCE
                        )
                        .authenticationEntryPoint(jsonAuthEntryPoint())
                )
                .authorizeHttpRequests(auth -> auth

                        // Public health endpoint for Render
                        // Public admin bootstrap availability check
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/health/**",
                                "/api/auth/admin/bootstrap/available"
                        ).permitAll()

                        // Public authentication endpoints
                        .requestMatchers(
                                "/api/auth/customer/register",
                                "/api/auth/customer/login",
                                "/api/auth/agent/login",
                                "/api/auth/admin/login",
                                "/api/auth/admin/bootstrap",
                                "/api/auth/verify-email"
                        ).permitAll()

                        // All other authentication endpoints require authentication
                        .requestMatchers("/api/auth/**").authenticated()

                        // OAuth2 endpoints
                        .requestMatchers("/oauth2/**", "/login/**").permitAll()

                        // WebSocket endpoint
                        .requestMatchers("/ws/**").permitAll()

                        // Role-based authorization
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/agent/**").hasAnyRole("AGENT", "ADMIN")

                        // All remaining endpoints require authentication
                        .anyRequest().authenticated()
                );

        // Enable Google OAuth2 only when credentials are configured.
        if (oauth2Enabled) {

            ClientRegistrationRepository repository =
                    clientRegistrationRepository.getIfAvailable();

            if (repository == null) {
                throw new IllegalStateException(
                        "OAuth2 is enabled but ClientRegistrationRepository is unavailable."
                );
            }

            http.oauth2Login(oauth2 -> oauth2
                    .authorizationEndpoint(endpoint ->
                            endpoint.authorizationRequestResolver(
                                    authorizationRequestResolver(repository)
                            )
                    )
                    .userInfoEndpoint(userInfo ->
                            userInfo.userService(customOAuth2UserService)
                    )
                    .successHandler(oAuth2SuccessHandler)
                    .failureHandler(oAuth2FailureHandler)
            );
        }

        http
                .authenticationProvider(authenticationProvider)
                .addFilterBefore(
                        jwtFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}
