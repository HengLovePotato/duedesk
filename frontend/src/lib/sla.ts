import type { SlaState, SlaTimer } from "../api/types";

/** Badge colours per SLA state (Tailwind classes). */
export const slaStyle: Record<SlaState, string> = {
  ON_TRACK: "bg-emerald-50 text-emerald-800 ring-emerald-200",
  AT_RISK: "bg-amber-50 text-amber-900 ring-amber-300",
  OVERDUE: "bg-rose-600 text-white ring-rose-600",
  PAUSED: "bg-slate-100 text-slate-600 ring-slate-200",
  MET: "bg-white text-emerald-700 ring-emerald-200",
  MISSED: "bg-white text-rose-700 ring-rose-200",
};

/** Share of the target already used, 0..1. Paused and achieved timers keep their last value. */
export function usedShare(timer: SlaTimer, targetMinutes: number): number {
  if (timer.state === "MET") return 1;
  if (timer.state === "MISSED" || timer.state === "OVERDUE") return 1;
  if (timer.remainingMinutes === null || targetMinutes <= 0) return 0;
  return Math.min(1, Math.max(0, 1 - timer.remainingMinutes / targetMinutes));
}
