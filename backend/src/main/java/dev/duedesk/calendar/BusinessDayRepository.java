package dev.duedesk.calendar;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusinessDayRepository extends JpaRepository<BusinessDay, Short> {

  List<BusinessDay> findAllByOrderByWeekdayAsc();
}
