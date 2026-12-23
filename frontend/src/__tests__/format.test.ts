import { describe, expect, it } from "vitest";
import {
  actionLabel,
  formatMinutes,
  formatRelative,
  formatTarget,
  initials,
  slaText,
} from "../lib/format";

describe("formatMinutes", () => {
  it.each([
    [0, "0m"],
    [45, "45m"],
    [60, "1h"],
    [135, "2h 15m"],
    [599, "9h 59m"],
    [1560, "26h"],
    [-80, "1h 20m"],
  ])("%i minutes -> %s", (minutes, expected) => {
    expect(formatMinutes(minutes)).toBe(expected);
  });
});

describe("formatTarget", () => {
  it("keeps targets in hours and minutes", () => {
    expect(formatTarget(30)).toBe("30m");
    expect(formatTarget(1620)).toBe("27h");
    expect(formatTarget(90)).toBe("1h 30m");
  });
});

describe("slaText", () => {
  it("describes every state", () => {
    expect(slaText("ON_TRACK", 135)).toBe("2h 15m left");
    expect(slaText("AT_RISK", 4)).toBe("4m left");
    expect(slaText("OVERDUE", -80)).toBe("1h 20m over");
    expect(slaText("PAUSED", 360)).toBe("Paused · 6h left");
    expect(slaText("MET", null)).toBe("Met");
    expect(slaText("MISSED", null)).toBe("Missed");
  });
});

describe("actionLabel", () => {
  it("says reopen only for resolved tickets", () => {
    expect(actionLabel("RESOLVED", "OPEN")).toBe("Reopen");
    expect(actionLabel("PENDING", "OPEN")).toBe("Mark open");
    expect(actionLabel("OPEN", "PENDING")).toBe("Wait on customer");
    expect(actionLabel("RESOLVED", "CLOSED")).toBe("Close");
  });
});

describe("initials", () => {
  it("ignores parenthesised notes", () => {
    expect(initials("Mei Ling (Bangsar outlet)")).toBe("ML");
    expect(initials("farah")).toBe("F");
  });
});

describe("formatRelative", () => {
  const now = new Date("2026-12-21T10:00:00Z");
  it("rounds to sensible units", () => {
    expect(formatRelative("2026-12-21T09:59:50Z", now)).toBe("just now");
    expect(formatRelative("2026-12-21T09:55:00Z", now)).toMatch(/5 minutes ago/);
    expect(formatRelative("2026-12-21T13:00:00Z", now)).toMatch(/in 3 hours/);
    expect(formatRelative("2026-12-20T10:00:00Z", now)).toMatch(/yesterday/);
  });
});
