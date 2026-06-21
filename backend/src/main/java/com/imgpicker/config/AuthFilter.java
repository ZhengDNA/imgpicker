package com.imgpicker.config;

import com.imgpicker.service.AuthService;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Order(2)
public class AuthFilter implements Filter {

    private final AuthService authService;

    public AuthFilter(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String path = req.getRequestURI();

        // Skip auth for login endpoint and static resources
        if (path.equals("/api/auth/login") || path.startsWith("/assets/") ||
                path.equals("/") || path.equals("/index.html") || path.endsWith(".ico")) {
            chain.doFilter(request, response);
            return;
        }

        // Only protect /api/** endpoints
        if (!path.startsWith("/api/")) {
            chain.doFilter(request, response);
            return;
        }

        String authHeader = req.getHeader("Authorization");
        String token = null;
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        }
        // Also check query parameter for image/asset requests
        if (token == null) {
            token = req.getParameter("token");
        }

        if (token == null || authService.validateToken(token) == null) {
            res.setStatus(401);
            res.setContentType("application/json");
            res.getWriter().write("{\"error\":\"Unauthorized\",\"message\":\"Please login first\"}");
            return;
        }

        chain.doFilter(request, response);
    }
}
