package com.imgpicker.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
@Order(1)
public class LoggingFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(LoggingFilter.class);

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(req);
        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(res);

        long start = System.currentTimeMillis();
        try {
            chain.doFilter(requestWrapper, responseWrapper);
        } finally {
            long elapsed = System.currentTimeMillis() - start;
            logRequest(requestWrapper, elapsed);
            logResponse(responseWrapper);
            responseWrapper.copyBodyToResponse();
        }
    }

    private void logRequest(ContentCachingRequestWrapper req, long elapsed) {
        String method = req.getMethod();
        String uri = req.getRequestURI();
        String query = req.getQueryString();
        String fullUri = query != null ? uri + "?" + query : uri;
        String remote = req.getRemoteAddr();
        String contentType = req.getContentType();

        // Skip logging binary/image request bodies
        String body = "";
        if (contentType == null || !contentType.startsWith("image/")) {
            byte[] buf = req.getContentAsByteArray();
            if (buf.length > 0 && buf.length < 2048) {
                body = new String(buf, StandardCharsets.UTF_8).trim();
            }
        }

        if (body.isEmpty()) {
            log.info("REQ  {} {} from {} ({}ms)", method, fullUri, remote, elapsed);
        } else {
            log.info("REQ  {} {} from {} body={} ({}ms)", method, fullUri, remote, body, elapsed);
        }
    }

    private void logResponse(ContentCachingResponseWrapper res) {
        int status = res.getStatus();
        String contentType = res.getContentType();

        // Skip logging binary/image response bodies
        if (contentType != null && (contentType.startsWith("image/") ||
                contentType.startsWith("application/octet-stream"))) {
            log.info("RESP {} [binary {}]", status, contentType);
            return;
        }

        byte[] buf = res.getContentAsByteArray();
        if (buf.length == 0) {
            log.info("RESP {} (empty)", status);
            return;
        }
        if (buf.length > 1024) {
            log.info("RESP {} ({} bytes)", status, buf.length);
            return;
        }
        String body = new String(buf, StandardCharsets.UTF_8).trim();
        log.info("RESP {} body={}", status, body);
    }
}
