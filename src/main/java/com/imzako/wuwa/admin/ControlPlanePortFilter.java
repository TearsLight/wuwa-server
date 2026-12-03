package com.imzako.wuwa.admin;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.imzako.wuwa.config.WuwaProperties;

@Component
class ControlPlanePortFilter extends OncePerRequestFilter {

    private final WuwaProperties properties;

    ControlPlanePortFilter(WuwaProperties properties) {
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        boolean controlPort = request.getLocalPort() == properties.controlPort();
        boolean controlPath = isControlPath(request.getRequestURI());

        if (controlPort != controlPath) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isControlPath(String path) {
        return "/".equals(path)
                || path.startsWith("/panel/")
                || path.startsWith("/api/auth/")
                || path.equals("/api/gateway")
                || path.startsWith("/api/gateway/")
                || path.equals("/api/assets")
                || path.startsWith("/api/assets/")
                || path.equals("/api/progress")
                || path.startsWith("/api/progress/");
    }
}
