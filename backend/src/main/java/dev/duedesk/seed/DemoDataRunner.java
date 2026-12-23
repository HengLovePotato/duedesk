package dev.duedesk.seed;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Seeds demo data at startup when {@code SEED_DEMO_DATA=true} and the database is empty. */
@Component
@ConditionalOnProperty(name = "duedesk.seed.enabled", havingValue = "true")
public class DemoDataRunner implements ApplicationRunner {

  private final DemoDataSeeder seeder;

  public DemoDataRunner(DemoDataSeeder seeder) {
    this.seeder = seeder;
  }

  @Override
  public void run(ApplicationArguments args) {
    seeder.seedIfEmpty();
  }
}
