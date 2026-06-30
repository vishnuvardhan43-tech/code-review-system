package com.vishnu.code_review_assistant.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TracingFilter extends OncePerRequestFilter {

    private static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    private static final String GITHUB_DELIVERY_HEADER = "X-GitHub-Delivery";
    private static final String MDC_CORRELATION_ID = "correlationId";
    private static final String MDC_WEBHOOK_DELIVERY_ID = "webhookDeliveryId";
    private static final String MDC_REQUEST_URI = "requestUri";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String correlationId = resolveCorrelationId(request);
        String deliveryId = request.getHeader(GITHUB_DELIVERY_HEADER);

        try {
            MDC.put(MDC_CORRELATION_ID, correlationId);
            MDC.put(MDC_REQUEST_URI, request.getRequestURI());

            if (deliveryId != null && !deliveryId.isEmpty()) {
                MDC.put(MDC_WEBHOOK_DELIVERY_ID, deliveryId);
            }

            response.setHeader(CORRELATION_ID_HEADER, correlationId);

            if (log.isTraceEnabled()) {
                log.trace("TracingFilter: correlationId={}, deliveryId={}, uri={}",
                        correlationId, deliveryId, request.getRequestURI());
            }

            filterChain.doFilter(request, response);

        } finally {
            MDC.remove(MDC_CORRELATION_ID);
            MDC.remove(MDC_WEBHOOK_DELIVERY_ID);
            MDC.remove(MDC_REQUEST_URI);
        }
    }

    private String resolveCorrelationId(HttpServletRequest request) {
        String headerId = request.getHeader(CORRELATION_ID_HEADER);
        if (headerId != null && !headerId.isEmpty() && !"undefined".equals(headerId)) {
            return headerId;
        }
        return UUID.randomUUID().toString();
    }
}
