import { useEffect, useRef, useState } from "react";

export function usePreparedValue<Value>(
  initial: Value,
  prepare: (value: Value) => Promise<unknown>,
) {
  const [selection, setSelection] = useState({
    value: initial,
    requested: initial,
  });
  const revision = useRef(0);
  useEffect(
    () => () => {
      revision.current++;
    },
    [],
  );

  async function select(next: Value) {
    const current = ++revision.current;
    setSelection((previous) => ({ ...previous, requested: next }));
    await prepare(next);
    if (current === revision.current)
      setSelection({ value: next, requested: next });
  }

  return {
    ...selection,
    pending: selection.value !== selection.requested,
    select,
  };
}
