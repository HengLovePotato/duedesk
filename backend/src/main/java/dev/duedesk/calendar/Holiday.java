package dev.duedesk.calendar;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** A whole day on which the business-hours clock does not run. */
@Entity
@Table(name = "holidays")
public class Holiday {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true)
  private LocalDate day;

  @Column(nullable = false, length = 100)
  private String name;

  protected Holiday() {}

  public Holiday(LocalDate day, String name) {
    this.day = day;
    this.name = name;
  }

  public Long getId() {
    return id;
  }

  public LocalDate getDay() {
    return day;
  }

  public String getName() {
    return name;
  }
}
