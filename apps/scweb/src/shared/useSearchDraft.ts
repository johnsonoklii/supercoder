import { useEffect, useRef, useState } from "react";

export function useSearchDraft(
  value: string,
  onChange: (value: string) => void,
  enabled = true,
) {
  const [draft, setDraft] = useState({
    source: value,
    value,
    submitted: value,
  });
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);

  useEffect(() => () => clearTimeout(timer.current), []);
  useEffect(() => {
    if (!enabled) clearTimeout(timer.current);
  }, [enabled]);

  if (value !== draft.source && value === draft.submitted) {
    setDraft({ ...draft, source: value });
  }

  function update(next: string) {
    clearTimeout(timer.current);
    setDraft((previous) => ({ ...previous, source: value, value: next }));
    timer.current = setTimeout(() => {
      setDraft((previous) => ({ ...previous, submitted: next }));
      onChange(next);
    }, 180);
  }

  function reset() {
    clearTimeout(timer.current);
    setDraft({ source: "", value: "", submitted: "" });
  }

  return {
    value:
      value === draft.source || value === draft.submitted ? draft.value : value,
    update,
    reset,
  };
}
