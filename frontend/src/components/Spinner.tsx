export function Spinner({ label = "Loading" }: { label?: string }) {
  return (
    <div role="status" className="flex items-center justify-center gap-3 p-10 text-sm text-ink-500">
      <span className="h-5 w-5 animate-spin rounded-full border-2 border-ink-200 border-t-ink-700" />
      {label}…
    </div>
  );
}
