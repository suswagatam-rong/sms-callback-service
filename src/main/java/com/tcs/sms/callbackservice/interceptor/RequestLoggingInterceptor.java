package com.tcs.sms.callbackservice.interceptor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
public class RequestLoggingInterceptor implements HandlerInterceptor {

    private static final String START_TIME_ATTRIBUTE = "requestStartTime";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_TIME_ATTRIBUTE, System.currentTimeMillis());

        logRequest(request);

        if (log.isDebugEnabled()) {
            log.debug("Incoming request method={} uri={} paramCount={} remoteAddr={} contentType={}",
                    request.getMethod(), request.getRequestURI(), request.getParameterMap().size(),
                    request.getRemoteAddr(), request.getContentType());
        }
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                           ModelAndView modelAndView) {
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        Long startTime = (Long) request.getAttribute(START_TIME_ATTRIBUTE);
        long durationMs = (startTime == null) ? -1L : (System.currentTimeMillis() - startTime);

        if (ex != null) {
            log.error("Request failed method={} uri={} status={} durationMs={}", request.getMethod(),
                    request.getRequestURI(), response.getStatus(), durationMs, ex);
            return;
        }

        if (log.isDebugEnabled()) {
            log.debug("Request completed method={} uri={} status={} durationMs={}", request.getMethod(),
                    request.getRequestURI(), response.getStatus(), durationMs);
        }
    }

    private void logRequest(HttpServletRequest request) {
        if (log.isInfoEnabled()) {
            Map<String, String[]> sourceMap = request.getParameterMap();
            Map<String, String[]> paramMap = new LinkedHashMap<>(sourceMap);

            StringBuilder sb = new StringBuilder();
            sb.append("\n--- INCOMING REQUEST ---\n");
            sb.append("Method: ").append(request.getMethod()).append("\n");
            sb.append("URI: ").append(request.getRequestURI()).append("\n");
            sb.append("Parameters: {\n");

            int count = 0;
            int total = paramMap.size();

            for (Map.Entry<String, String[]> entry : paramMap.entrySet()) {
                String key = entry.getKey();
                String[] values = entry.getValue();
                String value = (values != null && values.length > 0) ? values[0] : "";

                sb.append("  ").append(key).append(" = ").append(value);

                if (count < total - 1) {
                    sb.append(",");
                }
                sb.append("\n");
                count++;
            }

            sb.append("}\n-------------------------");

            log.info(sb.toString());
        }
    }
}
