package com.aiops.notificationservice.filter;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ServiceKeyFilter extends OncePerRequestFilter {

    private final String serviceApiKey;

    public ServiceKeyFilter(@Value("${security.service-api-key:}") String serviceApiKey) {
        this.serviceApiKey = serviceApiKey == null ? "" : serviceApiKey.trim();
    }

    @PostConstruct
    void validate() {
        if (serviceApiKey.length() < 16) {
            throw new IllegalStateException("SERVICE_API_KEY must be at least 16 characters.");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "/actuator/health".equals(path) || path.startsWith("/actuator/health/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String provided = request.getHeader("X-Service-Key");
        boolean matches = provided != null && MessageDigest.isEqual(
                provided.trim().getBytes(StandardCharsets.UTF_8),
                serviceApiKey.getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"Valid X-Service-Key header required.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
