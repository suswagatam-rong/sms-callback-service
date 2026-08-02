package com.tcs.sms.callbackservice.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.concurrent.LinkedBlockingQueue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CallbackRequestThrottlingFilterTest {

    private ThreadPoolTaskExecutor executor;
    private CallbackRequestThrottlingFilter filter;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private FilterChain filterChain;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        executor = mock(ThreadPoolTaskExecutor.class);
        when(executor.getThreadPoolExecutor()).thenReturn(new java.util.concurrent.ThreadPoolExecutor(1, 1, 0L,
                java.util.concurrent.TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(1)));

        filter = new CallbackRequestThrottlingFilter(executor, 1, 10, 1.0);

        request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/sms/callback/delivery");
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");

        response = mock(HttpServletResponse.class);
        responseWriter = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));

        filterChain = mock(FilterChain.class);
    }

    @Test
    void shouldRejectWhenQueueSaturated() throws ServletException, IOException, InterruptedException {
        java.util.concurrent.ThreadPoolExecutor threadPoolExecutor = new java.util.concurrent.ThreadPoolExecutor(1, 1,
                0L, java.util.concurrent.TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(1));
        threadPoolExecutor.execute(() -> {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) {
            }
        });
        threadPoolExecutor.execute(() -> {
            // Keep the queue occupied so the filter detects saturation.
        });
        when(executor.getThreadPoolExecutor()).thenReturn(threadPoolExecutor);

        Thread.sleep(50);

        filter.doFilterInternal(request, response, filterChain);

        Mockito.verify(response).setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        Mockito.verify(response).setContentType("text/plain;charset=UTF-8");
        assertEquals("Too many requests", responseWriter.toString());
    }
}
