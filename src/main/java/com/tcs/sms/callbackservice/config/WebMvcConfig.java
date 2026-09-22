package com.tcs.sms.callbackservice.config;

import com.tcs.sms.callbackservice.exception.GlobalExceptionHandler;
import com.tcs.sms.callbackservice.interceptor.RequestLoggingInterceptor;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurerAdapter;

@Configuration
@EnableWebMvc
@Import(SwaggerConfig.class)
@ComponentScan(
        basePackages = "com.tcs.sms.callbackservice",
        useDefaultFilters = false,
        includeFilters = {
                @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
                        com.tcs.sms.callbackservice.controller.SmsDeliveryCallbackController.class,
                        com.tcs.sms.callbackservice.interceptor.RequestLoggingInterceptor.class,
                        com.tcs.sms.callbackservice.exception.GlobalExceptionHandler.class
                })
        }
)
public class WebMvcConfig extends WebMvcConfigurerAdapter {

    private final RequestLoggingInterceptor requestLoggingInterceptor;

    public WebMvcConfig(RequestLoggingInterceptor requestLoggingInterceptor) {
        this.requestLoggingInterceptor = requestLoggingInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestLoggingInterceptor);
    }

    // --- Swagger UI Resource Handlers (REQUIRED for non-Spring Boot) ---
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("swagger-ui.html")
                .addResourceLocations("classpath:/META-INF/resources/");

        registry.addResourceHandler("/webjars/**")
                .addResourceLocations("classpath:/META-INF/resources/webjars/");
    }
}
