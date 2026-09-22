package com.tcs.sms.callbackservice.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.annotation.PropertySources;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
@EnableTransactionManagement
@ComponentScan(basePackages = "com.tcs.sms.callbackservice", useDefaultFilters = false, includeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
                // Services
                com.tcs.sms.callbackservice.service.SmsDeliveryCallbackService.class,
                com.tcs.sms.callbackservice.service.SmsDeliveryProcessor.class,
                // Repositories
                com.tcs.sms.callbackservice.repository.CersaiBulkSearchEnquiryRepository.class,
                com.tcs.sms.callbackservice.repository.SmsTransactionRepository.class,
                com.tcs.sms.callbackservice.repository.CallbackAuditRepository.class,
                // Filters
                com.tcs.sms.callbackservice.filter.CorrelationIdFilter.class,
                com.tcs.sms.callbackservice.filter.CallbackRequestThrottlingFilter.class })
})
@PropertySources({
        @PropertySource(value = "classpath:application-defaults.properties", ignoreResourceNotFound = true),
        @PropertySource(value = "classpath:application.properties", ignoreResourceNotFound = true),
        @PropertySource(value = "file:/opt/sms-config/application.properties", ignoreResourceNotFound = true)
})
public class AppConfig {

    @Bean
    public static PropertySourcesPlaceholderConfigurer propertyConfig() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    public DataSource dataSource(@Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.username}") String user,
            @Value("${spring.datasource.password}") String pass,
            @Value("${spring.datasource.driver-class-name:oracle.jdbc.OracleDriver}") String driver,
            @Value("${spring.datasource.hikari.maximum-pool-size:20}") int maxPoolSize,
            @Value("${spring.datasource.hikari.minimum-idle:5}") int minimumIdle,
            @Value("${spring.datasource.hikari.connection-timeout:30000}") long connectionTimeout) {

        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(url);
        ds.setUsername(user);
        ds.setPassword(pass);
        ds.setDriverClassName(driver);
        ds.setMaximumPoolSize(maxPoolSize);
        ds.setMinimumIdle(minimumIdle);
        ds.setConnectionTimeout(connectionTimeout);
        return ds;
    }

    @Bean
    public NamedParameterJdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new NamedParameterJdbcTemplate(dataSource);
    }

    @Bean(name = "transactionManager")
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean(name = "updateExecutor")
    public ThreadPoolTaskExecutor updateExecutor(
            @Value("${sms.callback.executor.update.core-pool-size:5}") int corePoolSize,
            @Value("${sms.callback.executor.update.max-pool-size:10}") int maxPoolSize,
            @Value("${sms.callback.executor.update.queue-capacity:100}") int queueCapacity,
            @Value("${sms.callback.executor.update.thread-name-prefix:update-thread-}") String prefix) {

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(prefix);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setTaskDecorator(new CorrelationIdTaskDecorator());
        executor.initialize();
        return executor;
    }
}
