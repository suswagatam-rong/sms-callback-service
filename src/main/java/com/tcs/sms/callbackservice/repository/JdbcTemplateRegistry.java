package com.tcs.sms.callbackservice.repository;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

@Component
public class JdbcTemplateRegistry {

    private final Map<DatabaseInstance, NamedParameterJdbcTemplate> jdbcTemplates;

    public JdbcTemplateRegistry(Map<DatabaseInstance, NamedParameterJdbcTemplate> jdbcTemplates) {
        this.jdbcTemplates = new EnumMap<DatabaseInstance, NamedParameterJdbcTemplate>(jdbcTemplates);
    }

    @NonNull
    public NamedParameterJdbcTemplate getRequired(@NonNull DatabaseInstance databaseInstance) {
        NamedParameterJdbcTemplate jdbcTemplate = jdbcTemplates.get(databaseInstance);
        if (jdbcTemplate == null) {
            throw new IllegalStateException("No JDBC template configured for database instance: " + databaseInstance);
        }
        return jdbcTemplate;
    }
}
