import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import type { SlaTimer } from "../api/types";
import { PriorityBadge, SlaBadge, StatusBadge } from "../components/Badges";
import { ErrorMessage } from "../components/ErrorMessage";
import { SlaTimerCard } from "../components/SlaTimerCard";
import { ApiError } from "../api/client";
import { usedShare } from "../lib/sla";

const timer = (over: Partial<SlaTimer>): SlaTimer => ({
  dueAt: "2026-12-21T10:00:00Z",
  warnAt: "2026-12-21T09:00:00Z",
  achievedAt: null,
  state: "ON_TRACK",
  remainingMinutes: 120,
  ...over,
});

describe("badges", () => {
  it("labels SLA badges for screen readers", () => {
    render(<SlaBadge label="Resolve" timer={timer({ state: "OVERDUE", remainingMinutes: -80 })} />);
    expect(screen.getByLabelText("Resolve: 1h 20m over")).toBeInTheDocument();
  });

  it("shows human status and priority labels", () => {
    render(
      <>
        <StatusBadge status="PENDING" />
        <PriorityBadge priority="URGENT" />
      </>,
    );
    expect(screen.getByText("Waiting on customer")).toBeInTheDocument();
    expect(screen.getByText("Urgent")).toBeInTheDocument();
  });
});

describe("SlaTimerCard", () => {
  it("shows the share of the target used", () => {
    render(
      <SlaTimerCard
        title="Resolution"
        timer={timer({ remainingMinutes: 120 })}
        targetMinutes={480}
        businessHours
      />,
    );
    expect(screen.getByRole("progressbar", { name: "Resolution time used" })).toHaveAttribute(
      "aria-valuenow",
      "75",
    );
    expect(screen.getByText("8h business")).toBeInTheDocument();
    expect(screen.getByText("2h left")).toBeInTheDocument();
  });

  it("switches to the achieved time once met", () => {
    render(
      <SlaTimerCard
        title="First response"
        timer={timer({ state: "MET", achievedAt: "2026-12-21T09:30:00Z", remainingMinutes: null })}
        targetMinutes={30}
        businessHours={false}
      />,
    );
    expect(screen.getByText("Achieved")).toBeInTheDocument();
    expect(screen.getByText("30m 24/7")).toBeInTheDocument();
  });

  it("clamps usedShare between 0 and 1", () => {
    expect(usedShare(timer({ remainingMinutes: 600 }), 480)).toBe(0);
    expect(usedShare(timer({ state: "OVERDUE", remainingMinutes: -5 }), 480)).toBe(1);
    expect(usedShare(timer({ state: "PAUSED", remainingMinutes: 240 }), 480)).toBe(0.5);
  });
});

describe("ErrorMessage", () => {
  it("renders API errors as alerts and nothing when empty", () => {
    const { rerender } = render(<ErrorMessage error={null} />);
    expect(screen.queryByRole("alert")).toBeNull();
    rerender(
      <ErrorMessage
        error={new ApiError(409, "invalid_transition", "A CLOSED ticket cannot be moved to OPEN.")}
      />,
    );
    expect(screen.getByRole("alert")).toHaveTextContent("A CLOSED ticket cannot be moved to OPEN.");
  });
});
