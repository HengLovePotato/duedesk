// End-to-end smoke test: drives the real UI against a running stack seeded with demo data.
//
//   BASE_URL=http://localhost:4173 CHROME_PATH=/usr/bin/google-chrome npm run e2e
//   SCREENSHOT_DIR=../docs/screenshots ... npm run e2e   # also refresh README screenshots
//
// Fails on any failed step, any browser console error and any uncaught page error.
import { mkdirSync } from "node:fs";
import { join } from "node:path";
import { chromium, devices } from "playwright-core";

const BASE_URL = process.env.BASE_URL ?? "http://localhost:4173";
const CHROME_PATH = process.env.CHROME_PATH ?? "/usr/bin/google-chrome";
const SHOTS = process.env.SCREENSHOT_DIR;
const PASSWORD = "duedesk-demo";
// Makes texts unique across reruns; omitted for screenshots, which are taken on a fresh seed.
const tag = SHOTS ? "" : ` [${Date.now().toString(36)}]`;

const problems = [];
let step = "";

function log(message) {
  console.log(`  ✓ ${message}`);
}

async function shot(page, name) {
  if (!SHOTS) return;
  mkdirSync(SHOTS, { recursive: true });
  await page.waitForTimeout(300);
  await page.screenshot({ path: join(SHOTS, `${name}.png`) });
}

function watch(page, label) {
  page.on("console", (msg) => {
    if (msg.type() === "error")
      problems.push(`[${label}] console error during "${step}": ${msg.text()}`);
  });
  page.on("pageerror", (err) =>
    problems.push(`[${label}] page error during "${step}": ${err.message}`),
  );
}

async function signIn(page, email) {
  step = `sign in as ${email}`;
  await page.goto(`${BASE_URL}/login`);
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByRole("button", { name: "Sign in" }).click();
  await page.waitForURL((url) => !url.pathname.startsWith("/login"));
}

async function signOut(page) {
  step = "sign out";
  await page.getByRole("button", { name: "Sign out" }).first().click();
  await page.waitForURL("**/login");
}

async function run() {
  const browser = await chromium.launch({
    executablePath: CHROME_PATH,
    args: ["--no-sandbox", "--disable-background-networking", "--disable-sync", "--no-first-run"],
  });
  try {
    // ---------------------------------------------------------------- desktop journeys
    const context = await browser.newContext({
      viewport: { width: 1440, height: 900 },
      deviceScaleFactor: 2,
    });
    const page = await context.newPage();
    watch(page, "desktop");

    step = "login page";
    await page.goto(`${BASE_URL}/login`);
    await page.getByRole("heading", { name: "Sign in" }).waitFor();
    await shot(page, "login");
    log("login page renders");

    // Agent: dashboard, queue, work a ticket.
    await signIn(page, "aisha@duedesk.test");
    step = "dashboard";
    await page.getByRole("heading", { name: "Dashboard" }).waitFor();
    await page.getByRole("heading", { name: "Breaching next" }).waitFor();
    await shot(page, "dashboard");
    log("agent sees the dashboard");

    step = "queue";
    await page.getByRole("link", { name: "Tickets", exact: true }).click();
    await page.getByRole("tab", { name: "All open" }).click();
    await page.getByRole("table").getByText("Card terminal at the Bangsar counter").waitFor();
    const rows = await page.getByRole("table").getByRole("row").count();
    if (rows < 5) throw new Error(`expected a seeded queue, found ${rows - 1} rows`);
    await shot(page, "queue");
    await page.getByRole("tab", { name: "Overdue" }).click();
    await page.getByRole("table").getByText("Supplier invoice portal").waitFor();
    log(`queue lists ${rows - 1} open tickets and the overdue view filters`);

    step = "search";
    await page.getByRole("tab", { name: "Everything" }).click();
    await page.getByLabel("Search tickets").fill("Wi-Fi");
    await page.getByRole("table").getByText("Wi-Fi drops every afternoon").waitFor();
    await page.getByRole("link", { name: /Wi-Fi drops every afternoon/ }).click();
    step = "ticket detail";
    await page
      .getByRole("heading", { name: "Wi-Fi drops every afternoon at Mont Kiara" })
      .waitFor();
    await page
      .getByLabel("Resolution SLA")
      .getByText(/Paused/)
      .first()
      .waitFor();
    log("search finds a pending ticket whose resolution clock is paused");

    step = "internal note";
    await page.getByRole("radio", { name: "Internal note" }).click();
    await page.getByLabel("Internal note").fill(`Router firmware is two versions behind.${tag}`);
    await page.getByRole("button", { name: "Add note" }).click();
    await page.getByText(`Router firmware is two versions behind.${tag}`).waitFor();
    log("agent adds an internal note");

    step = "open the new barista ticket";
    await page.goto(`${BASE_URL}/tickets?view=all&q=roster`);
    await page.getByRole("link", { name: /roster app/ }).click();
    await page.getByRole("heading", { name: /roster app/ }).waitFor();
    step = "assign to self";
    await page.getByLabel("Assignee").selectOption({ label: "Aisha Karim" });
    await page.getByLabel("Ticket details").getByText("assigned it to Aisha Karim").waitFor();
    step = "reply and wait on customer";
    await page
      .getByLabel("Reply", { exact: true })
      .fill(`Hi Mei, what's Hana's email address?${tag}`);
    await page.getByLabel("and set status").selectOption("PENDING");
    await page.getByRole("button", { name: "Send reply" }).click();
    await page.getByText("Waiting on customer").first().waitFor();
    await page.getByLabel("First response SLA").getByText("Met").waitFor();
    await shot(page, "ticket");
    log("agent assigns, replies and parks the ticket as waiting on customer; first response met");

    step = "settings (agent read-only)";
    await page.getByRole("link", { name: "SLA settings" }).click();
    await page.getByText("Only admins can change these settings.").waitFor();
    await signOut(page);
    log("agent sees read-only SLA settings");

    // Requester: sees only own tickets, raises one, replies to the pending ticket.
    await signIn(page, "mei@lantern.test");
    step = "requester list";
    await page.getByRole("heading", { name: "My tickets" }).waitFor();
    if (await page.getByText("Supplier invoice portal").count())
      throw new Error("requester sees someone else's ticket");
    step = "requester replies";
    await page
      .getByRole("link", { name: /roster app/ })
      .first()
      .click();
    if (await page.getByText(/Router firmware/).count())
      throw new Error("requester can see an internal note");
    await page.getByLabel("Reply", { exact: true }).fill(`It's hana@lantern.test - thanks!${tag}`);
    await page.getByRole("button", { name: "Send reply" }).click();
    await page.getByText(`It's hana@lantern.test - thanks!${tag}`).waitFor();
    log("requester replies; no internal notes or staff controls visible");

    step = "requester raises a ticket";
    await page.getByRole("link", { name: "New ticket" }).first().click();
    await page.getByLabel("Subject").fill(`Menu screen is flickering${tag}`);
    await page
      .getByLabel("What's happening?")
      .fill("The TV menu board by the counter flickers every few seconds.");
    await shot(page, "new-ticket");
    await page.getByRole("button", { name: "Submit ticket" }).click();
    await page.getByRole("heading", { name: `Menu screen is flickering${tag}` }).waitFor();
    await page.getByText("New", { exact: true }).first().waitFor();
    await signOut(page);
    log("requester raises a ticket and lands on it");

    // Admin: settings and team.
    await signIn(page, "farah@duedesk.test");
    step = "admin settings";
    await page.getByRole("link", { name: "SLA settings" }).click();
    await page.getByRole("heading", { name: "Targets by priority" }).waitFor();
    await page.getByLabel("Holiday name").fill(`Team offsite${tag}`);
    await page.getByLabel("Holiday date").fill("2027-03-15");
    await page.getByRole("button", { name: "Add", exact: true }).click();
    await page.getByText(`Team offsite${tag}`).waitFor();
    await shot(page, "settings");
    await page.getByRole("button", { name: `Remove Team offsite${tag}` }).click();
    await page.getByText(`Team offsite${tag}`).waitFor({ state: "detached" });
    log("admin adds and removes a holiday");

    step = "team";
    await page.getByRole("link", { name: "Team" }).click();
    await page.getByRole("heading", { name: "Team" }).waitFor();
    await page.getByText("ben@duedesk.test").waitFor();
    await shot(page, "team");
    log("admin sees the team page");

    step = "not found";
    await page.goto(`${BASE_URL}/tickets/999999`);
    await page.getByRole("heading", { name: "We couldn't find that page" }).waitFor();
    log("unknown ticket shows the not-found page");
    await context.close();

    // ---------------------------------------------------------------- mobile
    const mobile = await browser.newContext({ ...devices["iPhone 13"] });
    const phone = await mobile.newPage();
    watch(phone, "mobile");
    await signIn(phone, "aisha@duedesk.test");
    step = "mobile queue";
    await phone.getByRole("button", { name: "Menu" }).click();
    await phone.getByRole("link", { name: "Tickets", exact: true }).click();
    await phone.getByRole("tab", { name: "All open" }).click();
    await phone.locator("ul").getByText("Card terminal at the Bangsar counter").waitFor();
    await shot(phone, "mobile-queue");
    log("mobile queue renders as cards");
    await mobile.close();
  } finally {
    await browser.close();
  }
}

try {
  await run();
} catch (err) {
  problems.push(`step "${step}" failed: ${err.message}`);
}

// The deliberate request for a missing ticket logs a 404 in the console; nothing else is allowed.
const real = problems.filter(
  (p) => !(p.includes('during "not found"') && p.includes("404 (Not Found)")),
);
if (real.length) {
  console.error("\nSmoke test failed:");
  for (const p of real) console.error(`  ✗ ${p}`);
  process.exit(1);
}
console.log("\nSmoke test passed with no console errors.");
