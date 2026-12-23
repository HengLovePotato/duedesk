package dev.duedesk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DuedeskApplication {

  public static void main(String[] args) {
    SpringApplication.run(DuedeskApplication.class, args);
  }
}
