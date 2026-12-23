import { useContext, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { Search, X } from "lucide-react";
import { api } from "../../shared/api";
import { statuses } from "../../shared/types";
import type { Project, Status } from "../../shared/types";
import { ErrorNotice } from "../../shared/ui";
import { useSearchDraft } from "../../shared/useSearchDraft";
import { useWorkspace } from "../workspaces/hooks";
import { PageLayout } from "../workspaces/PageLayout";
import { WorkspaceTransitionContext } from "../workspaces/navigation";
import { personalTaskFilters } from "./personal-task-queries";
import type { PersonalTaskView } from "./personal-task-queries";
import { PersonalTaskBoard } from "./PersonalTaskBoard";
import { PersonalTaskCreateDialog } from "./PersonalTaskCreateDialog";
import "./personal-tasks.css";

export function PersonalTasksPage({ view }: { view: PersonalTaskView }) {
  const workspace = useWorkspace();
  const navigate = useNavigate();
  const [creationStatus, setCreationStatus] = useState<Status | null>(null);
  const [params, setParams] = useSearchParams();
  const { status, search, projectId } = personalTaskFilters(params);
  const transition = useContext(WorkspaceTransitionContext);
  const searchDraft = useSearchDraft(
    search,
    (value) => filter("search", value),
    !transition.changingPage,
  );
  const title = view === "assigned" ? "我负责的" : "我参与的";
  const filtered = !!searchDraft.value || !!projectId || status !== "ALL";
  const projects = useQuery({
    queryKey: ["projects", workspace.id],
    queryFn: ({ signal }) =>
      api<Project[]>(
        `/workspaces/${workspace.id}/projects`,
        "GET",
        undefined,
        signal,
      ),
  });

  function filter(name: string, value: string) {
    setParams(
      (previous) => {
        const next = new URLSearchParams(previous);
        if (value) next.set(name, value);
        else next.delete(name);
        return next;
      },
      { replace: true },
    );
  }

  return (
    <PageLayout
      title={title}
      className="personal-tasks-page"
      context={workspace.name}
      description={
        view === "assigned"
          ? "当前工作空间内由你负责的任务，按最近更新排序。"
          : "当前工作空间内你已加入的任务，包含由你负责的任务。父子任务共享成员范围。"
      }
      filtered={filtered}
      controls={
        <>
          <label className="search">
            <Search size={16} />
            <input
              aria-label="搜索我的任务"
              placeholder="搜索任务、编号或项目"
              maxLength={200}
              value={searchDraft.value}
              onChange={(event) => searchDraft.update(event.target.value)}
            />
          </label>
          <select
            aria-label="筛选所属项目"
            value={projectId}
            onChange={(event) => filter("project", event.target.value)}
          >
            <option value="">全部项目</option>
            {projectId &&
              !projects.data?.some((project) => project.id === projectId) && (
                <option value={projectId}>所选项目不可访问</option>
              )}
            {projects.data?.map((project) => (
              <option key={project.id} value={project.id}>
                {project.name}
              </option>
            ))}
          </select>
          <select
            aria-label="筛选我的任务状态"
            value={status}
            onChange={(event) =>
              filter(
                "status",
                event.target.value === "ALL" ? "" : event.target.value,
              )
            }
          >
            <option value="ALL">全部状态</option>
            <option value="ACTIVE">未完成</option>
            {Object.entries(statuses).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
          {filtered && (
            <button
              className="icon"
              aria-label="清除任务筛选"
              title="清除任务筛选"
              onClick={() => {
                searchDraft.reset();
                setParams({}, { replace: true });
              }}
            >
              <X size={16} />
            </button>
          )}
        </>
      }
    >
      <ErrorNotice error={projects.error} />
      <PersonalTaskBoard
        workspaceId={workspace.id}
        view={view}
        status={status}
        projectId={projectId}
        search={search}
        canCreate={!!projects.data?.length && !projects.error}
        onCreate={setCreationStatus}
      />
      {creationStatus && (
        <PersonalTaskCreateDialog
          projects={projects.data ?? []}
          projectId={projectId}
          status={creationStatus}
          onClose={() => setCreationStatus(null)}
          onCreated={(issue) => {
            setCreationStatus(null);
            navigate(
              `/workspaces/${workspace.id}/projects/${issue.projectId}/issues/${issue.id}`,
            );
          }}
        />
      )}
    </PageLayout>
  );
}
