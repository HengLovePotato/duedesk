import { describe, expect, it } from "vitest";
import { buildQuery, defaultView, viewsFor } from "../lib/queueViews";

describe("queue views", () => {
  it("hides staff-only views from requesters", () => {
    expect(viewsFor(false).map((v) => v.id)).toEqual(["active", "resolved", "all"]);
    expect(viewsFor(true).map((v) => v.id)).toContain("overdue");
    expect(defaultView(true)).toBe("mine");
    expect(defaultView(false)).toBe("active");
  });

  it("combines a view with page filters", () => {
    expect(buildQuery("at-risk", true, { q: "  printer ", priority: "HIGH" })).toEqual({
      status: ["NEW", "OPEN", "PENDING"],
      sla: "at_risk",
      q: "printer",
      priority: ["HIGH"],
      sort: "due",
      page: 0,
      size: 20,
    });
  });

  it("uses the view's sort unless the user picked one, and falls back for unknown views", () => {
    expect(buildQuery("resolved", true, {}).sort).toBe("updated");
    expect(buildQuery("resolved", true, { sort: "newest" }).sort).toBe("newest");
    expect(buildQuery("overdue", false, {}).sla).toBeUndefined();
  });
});
