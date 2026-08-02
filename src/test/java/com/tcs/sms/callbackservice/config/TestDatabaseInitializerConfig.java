package com.tcs.sms.callbackservice.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.lang.NonNull;

import javax.sql.DataSource;

@TestConfiguration
public class TestDatabaseInitializerConfig {

    @Bean
    public DataSourceInitializer db1Initializer(@Qualifier("db1DataSource") @NonNull DataSource dataSource) {
        return createInitializer(dataSource);
    }

    @Bean
    public DataSourceInitializer db2Initializer(@Qualifier("db2DataSource") @NonNull DataSource dataSource) {
        return createInitializer(dataSource);
    }

    @Bean
    public DataSourceInitializer db3Initializer(@Qualifier("db3DataSource") @NonNull DataSource dataSource) {
        return createInitializer(dataSource);
    }

    @Bean
    public DataSourceInitializer db4Initializer(@Qualifier("db4DataSource") @NonNull DataSource dataSource) {
        return createInitializer(dataSource);
    }

    private DataSourceInitializer createInitializer(@NonNull DataSource dataSource) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new ClassPathResource("schema.sql"));

        DataSourceInitializer initializer = new DataSourceInitializer();
        initializer.setDataSource(dataSource);
        initializer.setDatabasePopulator(populator);
        return initializer;
    }
}
