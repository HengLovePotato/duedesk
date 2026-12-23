import type { ReactNode } from "react";

export function EmptyState({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-2 px-6 py-14 text-center">
      <svg
        aria-hidden
        viewBox="0 0 48 48"
        className="h-12 w-12 text-ink-200"
        fill="none"
        stroke="currentColor"
        strokeWidth="2.5"
      >
        <rect x="6" y="10" width="36" height="28" rx="5" />
        <path d="M6 28h10l3 4h10l3-4h10" />
      </svg>
      <p className="font-medium text-ink-800">{title}</p>
      {children && <div className="text-sm text-ink-500">{children}</div>}
    </div>
  );
}
