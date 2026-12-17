package com.Kabum.Kabum.Repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ProductVisitRepository {
    private final JdbcTemplate jdbc;

    public ProductVisitRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int incrementVisits(int id) {
        return jdbc.queryForObject("SELECT catalog.increment_product_visits(?)", Integer.class, id);
    }
}
