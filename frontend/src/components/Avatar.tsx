import { initials } from "../lib/format";

const palette = [
  "bg-sky-100 text-sky-800",
  "bg-violet-100 text-violet-800",
  "bg-emerald-100 text-emerald-800",
  "bg-amber-100 text-amber-800",
  "bg-rose-100 text-rose-800",
];

export function Avatar({
  name,
  id,
  size = "md",
}: {
  name: string;
  id: number;
  size?: "sm" | "md";
}) {
  const dims = size === "sm" ? "h-6 w-6 text-[10px]" : "h-8 w-8 text-xs";
  return (
    <span
      aria-hidden
      className={`inline-flex shrink-0 items-center justify-center rounded-full font-semibold ${dims} ${palette[id % palette.length]}`}
    >
      {initials(name)}
    </span>
  );
}
