# Tutorial: your first ten minutes with Duedesk

In this tutorial you will start Duedesk with demo data, look at the queue as an agent, park a
ticket while you wait on the customer, answer as the customer, and watch the SLA clock pause and
resume. You need Docker, or Java 21 + Node 22 + PostgreSQL 16 (see the
[README quick start](../README.md#quick-start)).

## 1. Start the demo

```bash
git clone https://github.com/HengLovePotato/duedesk.git
cd duedesk
docker compose up --build
```

When the logs say `Demo data seeded: 6 users and 14 tickets`, open <http://localhost:8081>.

The demo workspace is **Lantern & Co. Support**, the ops team of a small coffee-roaster chain. Its
business hours are Monday to Friday, 09:00–18:00 in Kuala Lumpur time, with Christmas Day and New
Year's Day as holidays.

## 2. Look at the queue as an agent

1. On the sign-in page, click **Agent** under *Demo accounts*, then **Sign in**. You are Aisha Karim.
2. The **Dashboard** shows tickets assigned to you, unassigned, **at risk** and **overdue**, plus
   *Breaching next*: the open tickets whose resolution is due soonest.
3. Click **Tickets**, then the **All open** tab. Each row has badges: **Reply** for the first
   response target and **Resolve** for resolution. Green means on track, amber is at risk, red is
   overdue, grey means paused. Times are *working* time: a "3h left" badge at 17:00 on a Friday
   means Monday at 11:00.

## 3. Reply and wait on the customer

1. Open **#1004 New barista needs a login for the roster app**.
2. In **Manage**, set **Assignee** to yourself. The status changes from *New* to *Open*.
3. Type a reply, such as "What's Hana's email address?", set **and set status** to
   *Waiting on customer*, and click **Send reply**.
4. Look at **Service level**: *First response* is now **Met**, and *Resolution* shows **Paused**
   with the working time that was left. While the ticket waits on Mei, the clock is stopped.

## 4. Answer as the requester

1. Click **Sign out**, then sign in with the **Requester** demo account (Mei Ling).
2. You only see Mei's tickets. Open #1004. There is no internal note and no *Manage* panel.
3. Reply with Hana's address. The ticket goes back to *Open* and the resolution clock resumes; its
   due date moved later by exactly the working time it spent waiting.

## 5. Change the rules as an admin

1. Sign out and sign in with the **Admin** demo account (Farah Rahman).
2. Open **SLA settings**. Change *Normal → First response* from 240 to 120 minutes and click
   **Save**. New *Normal* tickets now promise a two-hour reply; existing tickets keep the target
   they were opened with.
3. Add a holiday (for example your next team day). Business-hours clocks skip it.

## What you learned

* Each ticket has two SLA targets, measured in business hours or 24/7 depending on its priority.
* Waiting on the customer pauses the resolution clock; the customer's reply resumes it.
* Requesters see only their own tickets and public replies.

Next: read [how the SLA model works](ARCHITECTURE.md#the-sla-model), or the
[how-to guides](HOW-TO.md).
