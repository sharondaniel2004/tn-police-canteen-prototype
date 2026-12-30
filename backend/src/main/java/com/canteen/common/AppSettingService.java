package com.canteen.common;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AppSettingService {

    private final JdbcTemplate jdbcTemplate;

    public AppSettingService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String getString(String key, String fallback) {
        List<String> values = jdbcTemplate.queryForList(
                "SELECT setting_value FROM app_settings WHERE setting_key = ?",
                String.class, key);
        if (values.isEmpty() || values.get(0) == null || values.get(0).isBlank()) {
            return fallback;
        }
        return values.get(0).trim();
    }

    public void setString(String key, String value, String description) {
        jdbcTemplate.update(
                """
                INSERT INTO app_settings (setting_key, setting_value, description)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)
                """,
                key, value, description
        );
    }

    public int getInt(String key, int fallback) {
        String raw = getString(key, "");
        if (raw.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public BigDecimal getMonthlyLimit(String rankCategory) {
        List<BigDecimal> values = jdbcTemplate.queryForList(
                "SELECT monthly_amount FROM purchase_limits WHERE rank_category = ?",
                BigDecimal.class, rankCategory);
        return values.isEmpty() ? BigDecimal.ZERO : values.get(0);
    }
}
