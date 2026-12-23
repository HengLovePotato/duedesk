package dev.duedesk.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.duedesk.seed.DemoDataSeeder;
import dev.duedesk.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DemoDataSeederIT extends IntegrationTest {

  @Autowired DemoDataSeeder seeder;

  @Test
  void seedsAnEmptyDatabaseOnceWithUsableAccounts() throws Exception {
    assertThat(seeder.seedIfEmpty()).isTrue();
    assertThat(seeder.seedIfEmpty()).isFalse();
    assertThat(jdbc.queryForObject("SELECT count(*) FROM tickets", Integer.class)).isEqualTo(14);
    var login =
        postJson(
                "/api/v1/auth/login",
                null,
                "{\"email\": \"aisha@duedesk.test\", \"password\": \"duedesk-demo\"}")
            .andExpect(status().isOk());
    String token = "Bearer " + read(login, "$.token");
    getJson("/api/v1/dashboard", token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.byStatus.CLOSED").value(1))
        .andExpect(jsonPath("$.byStatus.PENDING").value(2));
    // The history obeys the schema's lifecycle constraints (checked by PostgreSQL on insert).
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM tickets WHERE status = 'OPEN' AND reopened_count = 1",
                Integer.class))
        .isEqualTo(1);
  }
}
