import { createContext, useContext, useMemo, useState, type ReactNode } from "react";
import type { ToolExecution, ToolExecutionRecord } from "../types";

interface ToolExecutionHistoryValue {
  records: ToolExecutionRecord[];
  remember: (execution: ToolExecution) => void;
}

const ToolExecutionHistoryContext = createContext<ToolExecutionHistoryValue | null>(null);

export function ToolExecutionHistoryProvider({ children }: { children: ReactNode }) {
  const [records, setRecords] = useState<ToolExecutionRecord[]>([]);
  const value = useMemo(
    () => ({
      records,
      remember(execution: ToolExecution) {
        setRecords((current) => [
          { execution, loadedAt: new Date().toISOString() },
          ...current.filter((record) => record.execution.executionId !== execution.executionId),
        ]);
      },
    }),
    [records],
  );

  return (
    <ToolExecutionHistoryContext.Provider value={value}>
      {children}
    </ToolExecutionHistoryContext.Provider>
  );
}

export function useToolExecutionHistory(): ToolExecutionHistoryValue {
  const value = useContext(ToolExecutionHistoryContext);
  if (!value) throw new Error("useToolExecutionHistory must be used within its provider.");
  return value;
}
