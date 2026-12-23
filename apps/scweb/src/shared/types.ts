export interface Profile {
  id: string;
  email: string;
  displayName: string;
  createdAt: string;
}
export type Role = "ADMIN" | "MEMBER";
export interface Workspace {
  id: string;
  name: string;
  role: Role;
}
export interface Project {
  id: string;
  workspaceId: string;
  name: string;
  projectKey: string;
  description: string;
  repositoryUrl: string;
  defaultBranch: string;
  role: Role;
  taskCount: number;
}
export interface Member {
  id: string;
  email: string;
  displayName: string;
  role: Role;
}
export const statuses = {
  BACKLOG: "待规划",
  READY: "待开始",
  IN_PROGRESS: "进行中",
  IN_REVIEW: "待验收",
  DONE: "已完成",
} as const;
export type Status = keyof typeof statuses;
export interface Issue {
  kind: "DEVELOPMENT" | "COORDINATION";
  id: string;
  projectId: string;
  number: number;
  parentId: string | null;
  title: string;
  description: string;
  acceptance: string;
  status: Status;
  assigneeId: string | null;
  branch: string;
  createdBy: string;
  version: number;
  createdAt: string;
  updatedAt: string;
  acceptedBy: string | null;
  acceptedAt: string | null;
  acceptanceNote: string | null;
}
export type TaskScope = "ALL" | "PARTICIPATING" | "ASSIGNED";
export interface TaskMember {
  id: string;
  email: string;
  displayName: string;
}
export interface TaskMembership {
  rootIssueId: string;
  canManage: boolean;
  canAssign: boolean;
  members: TaskMember[];
  coordinationLocked: boolean;
}
export interface Message {
  id: number;
  issueId: string;
  authorId: string;
  authorName: string;
  clientMessageId: string;
  body: string;
  createdAt: string;
}
export interface Invitation {
  id: string;
  workspaceId: string;
  workspaceName: string;
  email: string;
  expiresAt: string;
  acceptedAt: string | null;
  revoked: boolean;
}
export interface CreatedInvitation {
  id: string;
  token: string;
  email: string;
  expiresAt: string;
}
