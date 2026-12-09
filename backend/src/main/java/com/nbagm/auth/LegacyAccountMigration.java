package com.nbagm.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class LegacyAccountMigration implements ApplicationRunner {
    private final JdbcTemplate database;

    LegacyAccountMigration(JdbcTemplate database) {
        this.database = database;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Reuse the email as the principal so existing league saves keep the same owner.
        database.update("""
                insert into app_user (username, password, role)
                select email, concat(?, password_hash), 'USER'
                from user_account
                on duplicate key update id = app_user.id
                """, AccountPasswordEncoder.LEGACY_PREFIX);
    }
}
