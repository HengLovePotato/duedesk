import type { SlaTimer } from "../api/types";
import { formatDateTime, formatTarget, slaText } from "../lib/format";
import { slaStyle, usedShare } from "../lib/sla";

const barColor: Record<string, string> = {
  ON_TRACK: "bg-emerald-500",
  AT_RISK: "bg-amber-500",
  OVERDUE: "bg-rose-600",
  PAUSED: "bg-slate-400",
  MET: "bg-emerald-500",
  MISSED: "bg-rose-500",
};

export function SlaTimerCard({
  title,
  timer,
  targetMinutes,
  businessHours,
}: {
  title: string;
  timer: SlaTimer;
  targetMinutes: number;
  businessHours: boolean;
}) {
  const share = usedShare(timer, targetMinutes);
  const achieved = timer.achievedAt !== null;
  return (
    <section aria-label={`${title} SLA`} className="rounded-lg border border-ink-100 p-3">
      <div className="flex items-center justify-between gap-2">
        <h3 className="text-xs font-semibold uppercase tracking-wide text-ink-500">{title}</h3>
        <span
          className={`rounded-md px-1.5 py-0.5 text-xs font-medium ring-1 ring-inset ${slaStyle[timer.state]}`}
        >
          {slaText(timer.state, timer.remainingMinutes)}
        </span>
      </div>
      <div
        className="mt-2 h-1.5 overflow-hidden rounded-full bg-ink-100"
        role="progressbar"
        aria-label={`${title} time used`}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={Math.round(share * 100)}
      >
        <div
          className={`h-full rounded-full ${barColor[timer.state]}`}
          style={{ width: `${share * 100}%` }}
        />
      </div>
      <dl className="mt-2 grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5 text-xs text-ink-500">
        <dt>Target</dt>
        <dd className="whitespace-nowrap text-right text-ink-700">
          {formatTarget(targetMinutes)} {businessHours ? "business" : "24/7"}
        </dd>
        <dt>{achieved ? "Achieved" : "Due"}</dt>
        <dd className="whitespace-nowrap text-right text-ink-700">
          {formatDateTime(achieved ? timer.achievedAt! : timer.dueAt)}
        </dd>
      </dl>
    </section>
  );
}
