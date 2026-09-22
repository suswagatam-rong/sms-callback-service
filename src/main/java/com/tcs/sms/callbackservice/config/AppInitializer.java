package com.tcs.sms.callbackservice.config;

import java.util.Arrays;

import javax.servlet.Filter;
import javax.servlet.ServletRegistration;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.CompositeFilter;
import org.springframework.web.filter.DelegatingFilterProxy;
import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer;

@Configuration
public class AppInitializer extends AbstractAnnotationConfigDispatcherServletInitializer {

    @Override
    protected Class<?>[] getRootConfigClasses() {
        // Security, Data, Executor configs
        return new Class[] { SecurityConfig.class, AppConfig.class };
    }

    @Override
    protected Class<?>[] getServletConfigClasses() {
        // Web MVC config
        return new Class[] { WebMvcConfig.class };
    }

    @Override
    protected String[] getServletMappings() {
        return new String[] { "/" };
    }

    @Override
    protected Filter[] getServletFilters() {
        // 1. Spring Security (MUST be first)
        DelegatingFilterProxy securityProxy =
                new DelegatingFilterProxy("springSecurityFilterChain");

        // 2. Custom filters in guaranteed order via CompositeFilter
        CompositeFilter customFilters = new CompositeFilter();
        customFilters.setFilters(Arrays.asList(
                new DelegatingFilterProxy("correlationIdFilter"),
                new DelegatingFilterProxy("throttlingFilter")
        ));

        return new Filter[] { securityProxy, customFilters };
    }

    // Optional: Map DispatcherServlet to load on startup
    @Override
    protected void customizeRegistration(ServletRegistration.Dynamic registration) {
        registration.setLoadOnStartup(1);
    }
}
