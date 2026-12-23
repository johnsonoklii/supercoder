export interface ActivityChange {
  field: string;
  before: string | null;
  after: string | null;
}
export interface ActivityRecord {
  id: number;
  workspaceId: string;
  projectId: string | null;
  issueId: string | null;
  actorId: string;
  actorName: string;
  action: string;
  subjectId: string | null;
  subjectName: string | null;
  detail: string;
  changes: ActivityChange[];
  createdAt: string;
}
export const activityLabels: Record<string, string> = {
  TASK_CREATED: "创建任务",
  TASK_UPDATED: "更新任务",
  TASK_ACCEPTED: "验收通过",
  TASK_MEMBER_ADDED: "添加任务成员",
  TASK_MEMBER_REMOVED: "移除任务成员",
  TASK_ARCHIVED: "归档任务",
  TASK_RESTORED: "恢复任务",
  CHILD_ARCHIVED: "调整子任务范围",
  CHILD_RESTORED: "恢复子任务范围",
  PROJECT_CREATED: "创建项目",
  PROJECT_UPDATED: "更新项目",
  PROJECT_ARCHIVED: "归档项目",
  PROJECT_RESTORED: "恢复项目",
  PROJECT_MEMBER_ADDED: "添加项目成员",
  PROJECT_MEMBER_REMOVED: "移除项目成员",
  PROJECT_ROLE_CHANGED: "修改项目角色",
  WORKSPACE_CREATED: "创建工作空间",
  WORKSPACE_UPDATED: "更新空间名称",
  WORKSPACE_ROLE_CHANGED: "修改空间角色",
  WORKSPACE_MEMBER_REMOVED: "移除空间成员",
  INVITATION_CREATED: "生成空间邀请",
  INVITATION_ACCEPTED: "接受空间邀请",
  INVITATION_REVOKED: "撤销空间邀请",
};
export const fieldLabels: Record<string, string> = {
  title: "标题",
  description: "描述",
  acceptance: "验收标准",
  status: "状态",
  assigneeId: "负责人",
  branch: "计划分支",
  name: "名称",
  repositoryUrl: "仓库地址",
  defaultBranch: "默认分支",
  role: "角色",
};
