package com.techspree.bakebyapi.common.config;

import com.techspree.bakebyapi.common.web.ApiPaths;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Default-deny, stateless security. The only public routes, in this single allow-list and GET only,
 * are {@code GET /api/v1/stores}, {@code GET /api/v1/stores/{storeId}} (exactly one path segment),
 * {@code GET /api/v1/stores/{storeId}/operating-hours}, {@code GET
 * /api/v1/stores/{storeId}/delivery-zones/{pinCode}}, {@code GET /api/v1/categories} and {@code GET
 * /api/v1/categories/{categoryId}} (exactly one path segment), {@code GET /api/v1/products} and
 * {@code GET /api/v1/products/{productId}} (exactly one path segment); other deeper paths stay
 * private, and every other request needs authentication. 401 and 403 are handed to the global
 * exception handler, so they come back as {@code ErrorDetails} like every other error.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver)
      throws Exception {
    AuthenticationEntryPoint entryPoint =
        (request, response, ex) ->
            handlerExceptionResolver.resolveException(request, response, null, ex);
    AccessDeniedHandler accessDeniedHandler =
        (request, response, ex) ->
            handlerExceptionResolver.resolveException(request, response, null, ex);

    http.csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .authorizeHttpRequests(auth ->
            auth.requestMatchers(
                    HttpMethod.GET,
                    ApiPaths.V1 + "/stores",
                    ApiPaths.V1 + "/stores/*",
                    ApiPaths.V1 + "/stores/*/operating-hours",
                    ApiPaths.V1 + "/stores/*/delivery-zones/*",
                    ApiPaths.V1 + "/categories",
                    ApiPaths.V1 + "/categories/*",
                    ApiPaths.V1 + "/products",
                    ApiPaths.V1 + "/products/*")
                .permitAll()
                .anyRequest()
                .authenticated())
        .exceptionHandling(exceptions ->
            exceptions
                .authenticationEntryPoint(entryPoint)
                .accessDeniedHandler(accessDeniedHandler));
    return http.build();
  }
}
