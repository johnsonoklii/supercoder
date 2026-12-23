import {
  CheckCircle2,
  Circle,
  CircleDashed,
  CircleDot,
  Clock3,
} from "lucide-react";

export const taskStatusIcons = {
  BACKLOG: CircleDashed,
  READY: Circle,
  IN_PROGRESS: CircleDot,
  IN_REVIEW: Clock3,
  DONE: CheckCircle2,
};
