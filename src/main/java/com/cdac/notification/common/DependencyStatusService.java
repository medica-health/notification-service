package com.cdac.notification.common;

import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Checks PostgreSQL for {@code GET /api/health}. */
@Service
public class DependencyStatusService {

    private final DataSource dataSource;

    public DependencyStatusService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Map<String, String> status() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("postgres", postgresStatus());
        return result;
    }

    private String postgresStatus() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2) ? "up" : "down";
        } catch (Exception e) {
            return "down";
        }
    }
}
