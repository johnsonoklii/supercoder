import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowUpRight, GitBranch, RotateCcw } from "lucide-react";
import { api } from "../../shared/api";
import type { Issue, Project } from "../../shared/types";
import { ErrorNotice } from "../../shared/ui";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { useAction } from "../../shared/useAction";
import { gitBranchQueryOptions } from "./queries";
import "./git.css";

const labels = {
  UNMANAGED: "仅记录名称",
  PENDING: "等待创建",
  CREATING: "正在创建",
  READY: "已创建",
  FAILED: "创建失败",
  NEEDS_CONFIRMATION: "待管理员确认",
};

export function TaskGitBranch({
  issue,
  project,
}: {
  issue: Issue;
  project: Project;
}) {
  const query = useQuery(gitBranchQueryOptions(issue.id));
  const client = useQueryClient();
  const action = useAction();
  const [confirming, setConfirming] = useState(false);
  const branch = query.error ? undefined : query.data;

  async function update(operation: "retry" | "confirm") {
    await api(`/issues/${issue.id}/git-branch/${operation}`, "POST");
    await Promise.all([
      client.invalidateQueries({ queryKey: ["git-branch", issue.id] }),
      client.invalidateQueries({
        queryKey: ["activities", "issues", issue.id],
      }),
    ]);
  }

  return (
    <section className="context-section task-git-branch">
      <h3>
        开发分支{" "}
        {branch && branch.state !== "UNMANAGED" && (
          <span className={`badge git-state-${branch.state.toLowerCase()}`}>
            {labels[branch.state]}
          </span>
        )}
      </h3>
      <ErrorNotice error={query.error || action.error} />
      {!query.error && (
        <>
          <div className="branch">
            <GitBranch size={15} />
            {branch?.branchUrl &&
            (branch.state === "READY" ||
              branch.state === "NEEDS_CONFIRMATION") ? (
              <a
                href={branch.branchUrl}
                target="_blank"
                rel="noreferrer"
                title="在 GitHub 打开分支；私有仓库需登录有访问权限的 GitHub 账号"
              >
                {branch.branch}
                <ArrowUpRight size={12} />
              </a>
            ) : (
              <span>
                {branch?.branch ||
                  issue.branch ||
                  (query.isPending ? "正在获取…" : "未设置")}
              </span>
            )}
          </div>
          {branch?.baseBranch && (
            <small>
              基于 {branch.baseBranch}
              {branch.baseSha ? ` · ${branch.baseSha.slice(0, 8)}` : ""}
            </small>
          )}
          {branch?.state === "UNMANAGED" && issue.branch && (
            <small>仅记录名称，未关联远程分支</small>
          )}
          {branch?.error && <p className="git-branch-error">{branch.error}</p>}
          {branch?.state === "FAILED" && (
            <button
              className="text-button"
              disabled={action.pending}
              onClick={() => void action.run(() => update("retry"))}
            >
              <RotateCcw size={13} />
              {action.pending ? "正在重试…" : "重试创建分支"}
            </button>
          )}
          {branch?.state === "NEEDS_CONFIRMATION" &&
            project.role === "ADMIN" && (
              <button
                className="text-button"
                disabled={action.pending}
                onClick={() => setConfirming(true)}
              >
                核对并关联远程分支
              </button>
            )}
        </>
      )}
      {confirming && (
        <ConfirmDialog
          title="确认关联远程分支"
          confirmLabel="已核对，确认关联"
          description={`请先打开 GitHub 核对 ${branch?.branch} 确实由本任务创建。确认后关联现有分支，不会修改其内容；分支提交必须仍与记录的基线一致。`}
          onConfirm={() => update("confirm")}
          onClose={() => setConfirming(false)}
        />
      )}
    </section>
  );
}
