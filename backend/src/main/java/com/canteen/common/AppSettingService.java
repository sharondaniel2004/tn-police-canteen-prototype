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

    public int getInt(String key, int fallback) {
        List<String> values = jdbcTemplate.queryForList(
                "SELECT setting_value FROM app_settings WHERE setting_key = ?",
                String.class, key);
        if (values.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(values.get(0).trim());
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
