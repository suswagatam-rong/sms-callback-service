package com.tcs.sms.callbackservice.filter;

import com.tcs.sms.callbackservice.constants.AppConstants;
import com.tcs.sms.callbackservice.util.CorrelationIdHolder;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {

        String incomingCorrelationId = request.getHeader(AppConstants.CORRELATION_ID_HEADER);
        String correlationId = StringUtils.hasText(incomingCorrelationId)
                ? incomingCorrelationId
                : UUID.randomUUID().toString();

        log.debug("Assigning correlationId={} for method={} uri={} remoteAddr={}",
                correlationId, request.getMethod(), request.getRequestURI(), request.getRemoteAddr());

        CorrelationIdHolder.set(correlationId);
        MDC.put(AppConstants.CORRELATION_ID_MDC_KEY, correlationId);
        response.setHeader(AppConstants.CORRELATION_ID_HEADER, correlationId);

        try {
            filterChain.doFilter(request, response);
            log.debug("Completed request method={} uri={} status={} correlationId={}",
                    request.getMethod(), request.getRequestURI(), response.getStatus(), correlationId);
        } finally {
            CorrelationIdHolder.clear();
            MDC.remove(AppConstants.CORRELATION_ID_MDC_KEY);
        }
    }
}
