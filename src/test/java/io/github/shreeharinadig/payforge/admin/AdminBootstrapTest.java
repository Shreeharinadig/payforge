package io.github.shreeharinadig.payforge.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.shreeharinadig.payforge.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** What the startup step does for each combination of the two settings. */
@SpringBootTest
class AdminBootstrapTest {

    @Autowired
    private AdminService service;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTables() {
        TestDatabase.empty(jdbc);
    }

    private long admins() {
        return jdbc.queryForObject("SELECT count(*) FROM admin_account", Long.class);
    }

    @Test
    void noSettingsMeansNoAdminAndNoError() {
        new AdminBootstrap(new AdminProperties("", ""), service).run(null);

        assertThat(admins()).isZero();
    }

    @Test
    void bothSettingsCreateTheAdmin() {
        new AdminBootstrap(new AdminProperties("boot@example.com", "a-long-password-1"), service).run(null);

        assertThat(admins()).isEqualTo(1);
    }

    @Test
    void onlyOneSettingStopsStartup() {
        assertThatThrownBy(() -> new AdminBootstrap(
                new AdminProperties("boot@example.com", ""), service).run(null))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new AdminBootstrap(
                new AdminProperties("", "a-long-password-1"), service).run(null))
                .isInstanceOf(IllegalStateException.class);
        assertThat(admins()).isZero();
    }

    @Test
    void thePasswordNeverAppearsInTheSettingsText() {
        assertThat(new AdminProperties("a@example.com", "a-long-password-1").toString())
                .doesNotContain("a-long-password-1");
    }
}
