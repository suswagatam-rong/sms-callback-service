package com.tcs.sms.callbackservice.config;

import com.tcs.sms.callbackservice.repository.DatabaseInstance;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.lang.NonNull;

import javax.sql.DataSource;
import java.util.EnumMap;
import java.util.Map;

@Slf4j
@Configuration
public class DataSourceConfig {

    private static final String CREATE_DATASOURCE_MESSAGE = "Creating datasource bean for {}";

    @Bean
    @ConfigurationProperties("spring.datasource.db1")
    public DataSource db1DataSource() {
        log.info(CREATE_DATASOURCE_MESSAGE, DatabaseInstance.DB1);
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    @Bean
    @ConfigurationProperties("spring.datasource.db2")
    public DataSource db2DataSource() {
        log.info(CREATE_DATASOURCE_MESSAGE, DatabaseInstance.DB2);
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    @Bean
    @ConfigurationProperties("spring.datasource.db3")
    public DataSource db3DataSource() {
        log.info(CREATE_DATASOURCE_MESSAGE, DatabaseInstance.DB3);
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    @Bean
    @ConfigurationProperties("spring.datasource.db4")
    public DataSource db4DataSource() {
        log.info(CREATE_DATASOURCE_MESSAGE, DatabaseInstance.DB4);
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    @Bean
    @Primary
    public DataSource primaryDataSource(@Qualifier("db1DataSource") @NonNull DataSource db1DataSource) {
        log.debug("Registering DB1 as primary datasource");
        return db1DataSource;
    }

    @Bean
    public NamedParameterJdbcTemplate db1JdbcTemplate(@Qualifier("db1DataSource") @NonNull DataSource dataSource) {
        return new NamedParameterJdbcTemplate(dataSource);
    }

    @Bean
    public NamedParameterJdbcTemplate db2JdbcTemplate(@Qualifier("db2DataSource") @NonNull DataSource dataSource) {
        return new NamedParameterJdbcTemplate(dataSource);
    }

    @Bean
    public NamedParameterJdbcTemplate db3JdbcTemplate(@Qualifier("db3DataSource") @NonNull DataSource dataSource) {
        return new NamedParameterJdbcTemplate(dataSource);
    }

    @Bean
    public NamedParameterJdbcTemplate db4JdbcTemplate(@Qualifier("db4DataSource") @NonNull DataSource dataSource) {
        return new NamedParameterJdbcTemplate(dataSource);
    }

    @Bean("jdbcTemplateRegistryMap")
    public Map<DatabaseInstance, NamedParameterJdbcTemplate> jdbcTemplateRegistryMap(
            @Qualifier("db1JdbcTemplate") @NonNull NamedParameterJdbcTemplate db1JdbcTemplate,
            @Qualifier("db2JdbcTemplate") @NonNull NamedParameterJdbcTemplate db2JdbcTemplate,
            @Qualifier("db3JdbcTemplate") @NonNull NamedParameterJdbcTemplate db3JdbcTemplate,
            @Qualifier("db4JdbcTemplate") @NonNull NamedParameterJdbcTemplate db4JdbcTemplate) {

        Map<DatabaseInstance, NamedParameterJdbcTemplate> registry = new EnumMap<DatabaseInstance, NamedParameterJdbcTemplate>(
                DatabaseInstance.class);
        registry.put(DatabaseInstance.DB1, db1JdbcTemplate);
        registry.put(DatabaseInstance.DB2, db2JdbcTemplate);
        registry.put(DatabaseInstance.DB3, db3JdbcTemplate);
        registry.put(DatabaseInstance.DB4, db4JdbcTemplate);
        log.info("Registered JDBC templates for {} database instances", registry.size());
        return registry;
    }
}
