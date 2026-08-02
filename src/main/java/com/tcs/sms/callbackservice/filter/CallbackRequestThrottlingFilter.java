package com.tcs.sms.callbackservice.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import java.io.IOException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class CallbackRequestThrottlingFilter extends OncePerRequestFilter {

    private static final String CALLBACK_PATH = "/sms/callback/delivery";

    private final ThreadPoolTaskExecutor updateExecutor;
    private final Semaphore semaphore;
    private final int maxConcurrentRequests;
    private final long acquireTimeoutMs;
    private final double queueSaturationThreshold;

    public CallbackRequestThrottlingFilter(
            @Qualifier("updateExecutor") ThreadPoolTaskExecutor updateExecutor,
            @Value("${sms.callback.throttling.max-concurrent-requests:50}") int maxConcurrentRequests,
            @Value("${sms.callback.throttling.acquire-timeout-ms:50}") long acquireTimeoutMs,
            @Value("${sms.callback.throttling.queue-saturation-threshold:0.8}") double queueSaturationThreshold) {
        this.updateExecutor = updateExecutor;
        this.maxConcurrentRequests = Math.max(1, maxConcurrentRequests);
        this.acquireTimeoutMs = Math.max(0, acquireTimeoutMs);
        this.queueSaturationThreshold = Math.min(1.0, Math.max(0.0, queueSaturationThreshold));
        this.semaphore = new Semaphore(this.maxConcurrentRequests);
        log.info(
                "Initializing callback throttling filter maxConcurrentRequests={} acquireTimeoutMs={} queueSaturationThreshold={}",
                this.maxConcurrentRequests, this.acquireTimeoutMs, this.queueSaturationThreshold);
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (!CALLBACK_PATH.equals(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        if (isQueueSaturated(request, response)) {
            return;
        }

        boolean permitAcquired = false;
        try {
            permitAcquired = semaphore.tryAcquire(acquireTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while waiting for callback permit uri={} remoteAddr={}",
                    request.getRequestURI(), request.getRemoteAddr(), ex);
        }

        if (!permitAcquired) {
            int activeRequests = maxConcurrentRequests - semaphore.availablePermits();
            log.warn(
                    "Rejecting callback request due to overload uri={} remoteAddr={} activeRequests={} maxConcurrentRequests={}",
                    request.getRequestURI(), request.getRemoteAddr(), activeRequests, maxConcurrentRequests);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write("Too many requests");
            return;
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            semaphore.release();
        }
    }

    private boolean isQueueSaturated(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (updateExecutor == null || updateExecutor.getThreadPoolExecutor() == null) {
            return false;
        }

        int queueSize = updateExecutor.getThreadPoolExecutor().getQueue().size();
        int queueCapacity = queueSize + updateExecutor.getThreadPoolExecutor().getQueue().remainingCapacity();
        double saturation = queueCapacity == 0 ? 1.0 : (double) queueSize / queueCapacity;

        if (saturation >= queueSaturationThreshold) {
            log.warn(
                    "Rejecting callback request due to executor queue saturation uri={} remoteAddr={} queueSize={} queueCapacity={} saturation={} threshold={}",
                    request.getRequestURI(), request.getRemoteAddr(), queueSize, queueCapacity, saturation,
                    queueSaturationThreshold);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write("Too many requests");
            return true;
        }

        return false;
    }
}
