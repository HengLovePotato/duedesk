package dev.duedesk.seed;

import dev.duedesk.calendar.BusinessHoursCalendar;
import dev.duedesk.calendar.CalendarService;
import dev.duedesk.calendar.Holiday;
import dev.duedesk.calendar.HolidayRepository;
import dev.duedesk.calendar.SlaCalendar;
import dev.duedesk.sla.Priority;
import dev.duedesk.sla.SlaPolicy;
import dev.duedesk.sla.SlaPolicyRepository;
import dev.duedesk.ticket.EventType;
import dev.duedesk.ticket.Ticket;
import dev.duedesk.ticket.TicketComment;
import dev.duedesk.ticket.TicketCommentRepository;
import dev.duedesk.ticket.TicketEvent;
import dev.duedesk.ticket.TicketEventRepository;
import dev.duedesk.ticket.TicketRepository;
import dev.duedesk.ticket.TicketStatus;
import dev.duedesk.ticket.TicketWorkflow;
import dev.duedesk.ticket.TicketWorkflow.Change;
import dev.duedesk.ticket.TicketWorkflow.Context;
import dev.duedesk.user.Role;
import dev.duedesk.user.User;
import dev.duedesk.user.UserRepository;
import dev.duedesk.user.UserService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates demo accounts and a realistic queue for "Lantern &amp; Co.", a small coffee-roaster chain
 * whose three-person ops team supports four outlets.
 *
 * <p>Ticket histories are replayed through {@link TicketWorkflow} at back-dated instants. Ages are
 * given in <em>working</em> minutes before now, so the queue shows a useful mix of on-track,
 * at-risk, overdue, paused, met and missed timers whenever the seed is run.
 */
@Service
public class DemoDataSeeder {

  private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
  public static final String DEMO_PASSWORD = "duedesk-demo";

  private final UserRepository users;
  private final UserService userService;
  private final TicketRepository tickets;
  private final TicketCommentRepository comments;
  private final TicketEventRepository events;
  private final SlaPolicyRepository policies;
  private final HolidayRepository holidays;
  private final CalendarService calendarService;
  private final JdbcTemplate jdbc;
  private final Clock clock;

  public DemoDataSeeder(
      UserRepository users,
      UserService userService,
      TicketRepository tickets,
      TicketCommentRepository comments,
      TicketEventRepository events,
      SlaPolicyRepository policies,
      HolidayRepository holidays,
      CalendarService calendarService,
      JdbcTemplate jdbc,
      Clock clock) {
    this.users = users;
    this.userService = userService;
    this.tickets = tickets;
    this.comments = comments;
    this.events = events;
    this.policies = policies;
    this.holidays = holidays;
    this.calendarService = calendarService;
    this.jdbc = jdbc;
    this.clock = clock;
  }

  /** Seeds only an empty database; returns false if users already exist. */
  @Transactional
  public boolean seedIfEmpty() {
    if (users.count() > 0) {
      log.info("Demo seed skipped: database already has users");
      return false;
    }
    jdbc.update("UPDATE workspace_settings SET name = ? WHERE id = 1", "Lantern & Co. Support");
    holidays.save(new Holiday(LocalDate.of(2026, 12, 25), "Christmas Day"));
    holidays.save(new Holiday(LocalDate.of(2027, 1, 1), "New Year's Day"));

    User farah = staff("farah@duedesk.test", "Farah Rahman", Role.ADMIN);
    User aisha = staff("aisha@duedesk.test", "Aisha Karim", Role.AGENT);
    User ben = staff("ben@duedesk.test", "Ben Tan", Role.AGENT);
    User mei = staff("mei@lantern.test", "Mei Ling (Bangsar outlet)", Role.REQUESTER);
    User raj = staff("raj@lantern.test", "Raj Kumar (Mont Kiara outlet)", Role.REQUESTER);
    User sofia = staff("sofia@lantern.test", "Sofia Lim (Roastery)", Role.REQUESTER);

    Story s = new Story();

    // Active queue -------------------------------------------------------------------------
    s.ticket(
            "Card terminal at the Bangsar counter keeps rebooting",
            "The Ingenico terminal restarts every few minutes, mid-payment. We're taking cash only"
                + " and the lunch rush starts soon.",
            Priority.URGENT,
            mei,
            25)
        .by(mei);

    s.ticket(
            "Espresso machine #2 pressure gauge reads zero",
            "Group head 2 on the Mont Kiara machine shows 0 bar after the morning clean. Shots"
                + " are running through in 8 seconds.",
            Priority.HIGH,
            raj,
            70)
        .by(raj)
        .assign(ben, 5, ben);

    s.ticket(
            "Wi-Fi drops every afternoon at Mont Kiara",
            "Guest and staff Wi-Fi both drop around 3pm for 10-15 minutes. Orders on the tablet"
                + " get stuck when it happens.",
            Priority.NORMAL,
            raj,
            300)
        .by(raj)
        .assign(aisha, 20, aisha)
        .reply(
            aisha,
            45,
            "Thanks Raj. Could you send a photo of the router's front lights next time it drops?"
                + " That tells us if it's the line or the router.",
            TicketStatus.PENDING);

    s.ticket(
            "New barista needs a login for the roster app",
            "Hana starts on Monday at Bangsar. She needs a roster app account so she can see"
                + " her shifts.",
            Priority.LOW,
            mei,
            120)
        .by(mei);

    s.ticket(
            "CCTV camera 3 hasn't recorded since Friday",
            "The back-door camera at the roastery shows live video but there is no footage on"
                + " the recorder after Friday 6pm.",
            Priority.HIGH,
            sofia,
            400)
        .by(sofia)
        .assign(aisha, 10, aisha)
        .reply(aisha, 30, "Looking at the recorder remotely now.", null)
        .note(aisha, 60, "Disk 2 shows SMART warnings. Might need a replacement drive.");

    s.ticket(
            "Supplier invoice portal rejects our password",
            "The green-bean supplier's portal says our password expired, and the reset email"
                + " never arrives. Invoices are due this week.",
            Priority.NORMAL,
            sofia,
            1700)
        .by(sofia)
        .assign(ben, 60, ben)
        .reply(ben, 90, "I've asked the supplier's support team to resend the reset link.", null)
        .note(ben, 600, "Supplier says the reset goes to the old finance mailbox. Chasing.");

    s.ticket(
            "Roastery printer prints blank pages",
            "Labels come out blank on the Zebra printer. Tried a new roll.",
            Priority.NORMAL,
            sofia,
            900)
        .by(sofia)
        .assign(ben, 15, ben)
        .reply(
            ben,
            40,
            "Cleaned the print head remotely via the utility - try now?",
            TicketStatus.RESOLVED)
        .requesterReply(sofia, 200, "Still blank, sorry! It's printing the barcode only.")
        .note(ben, 230, "Probably darkness setting reset after firmware update.");

    s.ticket(
            "Email account for the new Cheras outlet manager",
            "Daniel joins as Cheras manager next week. He'll need email, the shared calendar and"
                + " access to the outlet drive.",
            Priority.NORMAL,
            farah,
            500)
        .by(farah)
        .assign(aisha, 30, aisha)
        .reply(
            aisha,
            60,
            "Account is ready. Can you confirm Daniel's personal email so we can send the"
                + " welcome link?",
            TicketStatus.PENDING);

    s.ticket(
            "Bluetooth speaker won't pair with the counter iPad",
            "The music speaker at Bangsar forgot the iPad after the power cut.",
            Priority.LOW,
            mei,
            30)
        .by(mei);

    // Recently resolved (feeds the 30-day compliance numbers) --------------------------------
    s.ticket(
            "Order more receipt paper rolls",
            "We're down to the last two rolls of 80mm thermal paper at Bangsar.",
            Priority.LOW,
            mei,
            1500)
        .by(mei)
        .assign(ben, 30, ben)
        .reply(ben, 60, "Ordered a box of 50, arriving Thursday.", TicketStatus.RESOLVED);

    s.ticket(
            "Shared folder for the new menu designs",
            "The design agency needs a folder they can upload the spring menu files to.",
            Priority.NORMAL,
            sofia,
            2600)
        .by(sofia)
        .assign(aisha, 20, aisha)
        .reply(
            aisha,
            50,
            "Created 'Menu - Spring' with an upload-only link for the agency.",
            TicketStatus.RESOLVED);

    s.ticket(
            "Walk-in fridge temperature alarm at the roastery",
            "Alarm is beeping and the display says 9C. Milk delivery arrives at 7am.",
            Priority.URGENT,
            sofia,
            3000)
        .by(sofia)
        .assign(ben, 50, ben)
        .reply(ben, 55, "Calling the refrigeration contractor now.", null)
        .transition(ben, 300, TicketStatus.RESOLVED);

    s.ticket(
            "Sunday sales missing from the POS report",
            "The weekly report shows zero sales for Sunday at Mont Kiara, but we were open.",
            Priority.HIGH,
            raj,
            3600)
        .by(raj)
        .assign(aisha, 10, aisha)
        .reply(
            aisha,
            40,
            "Found it - the terminal synced late. Re-ran the report.",
            TicketStatus.RESOLVED);

    s.ticket(
            "Update opening hours on the Google listing",
            "New hours from January: 7am to 9pm on weekdays.",
            Priority.LOW,
            mei,
            5400)
        .by(mei)
        .assign(aisha, 60, aisha)
        .reply(aisha, 120, "Updated on Google and on the website.", TicketStatus.RESOLVED)
        .transition(null, 3200, TicketStatus.CLOSED);

    log.info("Demo data seeded: 6 users and {} tickets", s.count);
    return true;
  }

  private User staff(String email, String name, Role role) {
    return userService.create(email, name, DEMO_PASSWORD, role);
  }

  /** A tiny DSL for replaying one ticket's history at back-dated instants. */
  private final class Story {
    private final Instant now = clock.instant();
    private final int atRisk = calendarService.settings().getAtRiskPercent();
    private final BusinessHoursCalendar business = calendarService.businessHours();
    private int count;

    Step ticket(
        String subject, String description, Priority priority, User requester, long ageMinutes) {
      SlaPolicy policy = policies.findById(priority).orElseThrow();
      SlaCalendar cal = policy.isBusinessHoursOnly() ? business : SlaCalendar.continuous();
      Instant created = ago(cal, ageMinutes);
      Ticket t = new Ticket(subject, description, requester);
      TicketWorkflow.open(t, priority, policy.target(), new Context(cal, atRisk, created));
      tickets.save(t);
      count++;
      return new Step(t, cal, created);
    }

    /** The latest instant whose working time until now is at least {@code minutes}. */
    private Instant ago(SlaCalendar cal, long minutes) {
      Duration target = Duration.ofMinutes(minutes);
      long lo = 0;
      long hi = Duration.ofDays(60).toSeconds();
      while (lo < hi) {
        long mid = (lo + hi) / 2;
        if (cal.between(now.minusSeconds(mid), now).compareTo(target) >= 0) {
          hi = mid;
        } else {
          lo = mid + 1;
        }
      }
      return now.minusSeconds(lo);
    }

    private final class Step {
      private final Ticket t;
      private final SlaCalendar cal;
      private final Instant created;

      Step(Ticket t, SlaCalendar cal, Instant created) {
        this.t = t;
        this.cal = cal;
        this.created = created;
      }

      private Instant at(long workingMinutesAfterCreation) {
        Instant at = cal.add(created, Duration.ofMinutes(workingMinutesAfterCreation));
        return at.isAfter(now) ? now : at;
      }

      private Context ctx(Instant at) {
        return new Context(cal, atRisk, at);
      }

      private void record(User actor, List<Change> changes, Instant at) {
        for (Change c : changes) {
          events.save(new TicketEvent(t, actor, c.type(), c.from(), c.to(), at));
        }
      }

      Step by(User creator) {
        record(
            creator, List.of(new Change(EventType.CREATED, null, t.getPriority().name())), created);
        return this;
      }

      Step assign(User agent, long minutes, User actor) {
        Instant at = at(minutes);
        record(actor, TicketWorkflow.assign(t, agent, ctx(at)), at);
        return this;
      }

      Step reply(User agent, long minutes, String body, TicketStatus thenStatus) {
        Instant at = at(minutes);
        TicketWorkflow.recordStaffReply(t, at);
        comments.save(new TicketComment(t, agent, body, false, at));
        record(agent, List.of(new Change(EventType.REPLIED, null, null)), at);
        if (thenStatus != null) {
          record(agent, TicketWorkflow.transition(t, thenStatus, ctx(at)), at);
        } else if (t.getStatus() == TicketStatus.NEW) {
          record(agent, TicketWorkflow.transition(t, TicketStatus.OPEN, ctx(at)), at);
        }
        return this;
      }

      Step note(User agent, long minutes, String body) {
        Instant at = at(minutes);
        comments.save(new TicketComment(t, agent, body, true, at));
        record(agent, List.of(new Change(EventType.NOTE_ADDED, null, null)), at);
        return this;
      }

      Step requesterReply(User requester, long minutes, String body) {
        Instant at = at(minutes);
        comments.save(new TicketComment(t, requester, body, false, at));
        record(requester, List.of(new Change(EventType.REPLIED, null, null)), at);
        record(requester, TicketWorkflow.requesterReplied(t, ctx(at)), at);
        return this;
      }

      Step transition(User actor, long minutes, TicketStatus status) {
        // Closing happens on the wall clock (auto-close), so offsets here may span closed days.
        Instant at = at(minutes);
        record(actor, TicketWorkflow.transition(t, status, ctx(at)), at);
        return this;
      }
    }
  }
}
