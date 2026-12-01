package com.dipali.fd.logging;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** One log line per /v1 request: ref, outcome, status, duration. No request data. */
@Component
public class RequestLogFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger("deposit-requests");
    private static final String ATTR_REF = "fd.transactionRef";
    private static final String ATTR_OUTCOME = "fd.outcome";

    public static void record(HttpServletRequest request, String transactionRef, String outcome) {
        request.setAttribute(ATTR_REF, transactionRef);
        request.setAttribute(ATTR_OUTCOME, outcome);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long timeMs = (System.nanoTime() - start) / 1_000_000;
            log.info("deposit method={} ref={} outcome={} status={} timeMs={}",
                    request.getMethod(),
                    request.getAttribute(ATTR_REF),
                    request.getAttribute(ATTR_OUTCOME),
                    response.getStatus(),
                    timeMs);
        }
    }
}
