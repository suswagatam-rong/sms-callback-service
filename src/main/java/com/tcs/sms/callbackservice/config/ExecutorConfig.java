package com.tcs.sms.callbackservice.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

@Slf4j
@Configuration
public class ExecutorConfig {

    @Bean(name = "updateExecutor")
    public ThreadPoolTaskExecutor updateExecutor(
            @Value("${sms.callback.executor.update.core-pool-size}") int corePoolSize,
            @Value("${sms.callback.executor.update.max-pool-size}") int maxPoolSize,
            @Value("${sms.callback.executor.update.queue-capacity}") int queueCapacity,
            @Value("${sms.callback.executor.update.thread-name-prefix}") String threadNamePrefix) {

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(threadNamePrefix);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setTaskDecorator(new CorrelationIdTaskDecorator());
        executor.initialize();

        return executor;
    }
}
