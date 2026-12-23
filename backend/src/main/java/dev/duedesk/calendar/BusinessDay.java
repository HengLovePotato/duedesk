package dev.duedesk.calendar;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalTime;

/** Opening hours for one ISO weekday. */
@Entity
@Table(name = "business_hours")
public class BusinessDay {

  @Id private Short weekday;

  @Column(name = "is_open", nullable = false)
  private boolean open;

  @Column(name = "open_time")
  private LocalTime openTime;

  @Column(name = "close_time")
  private LocalTime closeTime;

  protected BusinessDay() {}

  public DayOfWeek dayOfWeek() {
    return DayOfWeek.of(weekday);
  }

  public short getWeekday() {
    return weekday;
  }

  public boolean isOpen() {
    return open;
  }

  public LocalTime getOpenTime() {
    return openTime;
  }

  public LocalTime getCloseTime() {
    return closeTime;
  }

  public void openBetween(LocalTime openTime, LocalTime closeTime) {
    this.open = true;
    this.openTime = openTime;
    this.closeTime = closeTime;
  }

  public void close() {
    this.open = false;
    this.openTime = null;
    this.closeTime = null;
  }
}
