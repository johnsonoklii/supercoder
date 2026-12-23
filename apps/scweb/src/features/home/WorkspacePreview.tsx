import { useState } from "react";
import type { KeyboardEvent } from "react";
import {
  Check,
  CheckCheck,
  ChevronDown,
  ChevronRight,
  Circle,
  CircleDot,
  FolderKanban,
  Layers3,
  ListTodo,
  MessageSquare,
  MessagesSquare,
  Users,
} from "lucide-react";

export function WorkspacePreview() {
  const [tab, setTab] = useState<"discussion" | "subtasks">("discussion");

  function switchTab(event: KeyboardEvent<HTMLDivElement>) {
    if (!["ArrowLeft", "ArrowRight", "Home", "End"].includes(event.key)) return;
    event.preventDefault();
    const next =
      event.key === "Home"
        ? "discussion"
        : event.key === "End"
          ? "subtasks"
          : tab === "discussion"
            ? "subtasks"
            : "discussion";
    setTab(next);
    event.currentTarget
      .querySelector<HTMLButtonElement>(`#demo-${next}-tab`)
      ?.focus();
  }

  return (
    <div className="landing-preview-wrap">
      <div className="landing-preview-label">
        <span /> 一个任务，一段完整的协作记录{" "}
        <span className="landing-preview-hint">产品交互示意</span>
      </div>
      <section className="landing-preview" aria-label="任务工作台交互示意">
        <div className="landing-preview-chrome">
          <div>
            <i />
            <i />
            <i />
          </div>
          <span>Supercoder / 产品研发</span>
          <span className="landing-preview-chrome-end">
            <Layers3 size={12} />
          </span>
        </div>
        <div className="landing-preview-body">
          <aside className="landing-preview-sidebar" aria-label="示意工作空间">
            <div className="landing-preview-space">
              <b>S</b>
              <strong>
                产品研发<small>工作空间</small>
              </strong>
              <ChevronDown size={12} />
            </div>
            <span className="landing-preview-side-label">项目空间</span>
            <div className="landing-preview-project">
              <FolderKanban size={15} /> 官网改版 <ChevronDown size={11} />
            </div>
            <div className="landing-preview-nav">
              <span>
                <Layers3 size={14} /> 项目任务
              </span>
              <span className="is-current">
                <MessagesSquare size={14} /> 任务群
              </span>
              <span>
                <Users size={14} /> 成员
              </span>
            </div>
            <div className="landing-preview-side-bottom">
              <span className="landing-demo-avatar">林</span>
              <span>
                林夏<small>团队成员</small>
              </span>
            </div>
          </aside>
          <div className="landing-preview-room">
            <div className="landing-preview-room-heading">
              <span>
                官网改版 <ChevronRight size={11} /> WEB-24
              </span>
              <h3>一起完成产品首页</h3>
              <div>
                <span className="landing-demo-status">
                  <CircleDot size={11} /> 进行中
                </span>
                <span className="landing-demo-people">
                  <i>林</i>
                  <i>陈</i>
                  <i>周</i>
                  <small>3 位成员</small>
                </span>
              </div>
            </div>
            <div
              className="landing-preview-tabs"
              role="tablist"
              aria-label="工作台示意内容"
              onKeyDown={switchTab}
            >
              <button
                id="demo-discussion-tab"
                role="tab"
                aria-selected={tab === "discussion"}
                aria-controls="demo-discussion"
                tabIndex={tab === "discussion" ? 0 : -1}
                onClick={() => setTab("discussion")}
              >
                <MessagesSquare size={13} /> 任务群聊
              </button>
              <button
                id="demo-subtasks-tab"
                role="tab"
                aria-selected={tab === "subtasks"}
                aria-controls="demo-subtasks"
                tabIndex={tab === "subtasks" ? 0 : -1}
                onClick={() => setTab("subtasks")}
              >
                <ListTodo size={13} /> 子任务 <span>2</span>
              </button>
            </div>
            <div
              id="demo-discussion"
              role="tabpanel"
              tabIndex={0}
              hidden={tab !== "discussion"}
              aria-labelledby="demo-discussion-tab"
              className="landing-demo-discussion"
            >
              <div className="landing-demo-date">今天 · 目标和讨论都在这里</div>
              <div className="landing-demo-message">
                <span className="landing-demo-avatar">林</span>
                <div>
                  <header>
                    林夏 <time>10:24</time>
                  </header>
                  <p>
                    首页先讲清楚团队怎么协作。视觉保持简洁，重点展示任务和讨论。
                  </p>
                </div>
              </div>
              <div className="landing-demo-event">
                <Check size={12} /> 陈屿完成了子任务「首页信息结构」
              </div>
              <div className="landing-demo-message">
                <span className="landing-demo-avatar avatar-green">陈</span>
                <div>
                  <header>
                    陈屿 <time>10:32</time>
                  </header>
                  <p>
                    信息结构已经整理好了，设计可以接着往下做。验收标准也补在右侧了。
                  </p>
                </div>
              </div>
              <div className="landing-demo-message">
                <span className="landing-demo-avatar avatar-orange">周</span>
                <div>
                  <header>
                    周可 <time>10:35</time>
                  </header>
                  <p>收到，我先看前面的讨论，接着完成页面设计。</p>
                </div>
              </div>
              <div className="landing-demo-composer">
                <MessageSquare size={14} />
                <span>讨论、决策与交接，跟随任务留存</span>
              </div>
            </div>
            <div
              id="demo-subtasks"
              role="tabpanel"
              tabIndex={0}
              hidden={tab !== "subtasks"}
              aria-labelledby="demo-subtasks-tab"
              className="landing-demo-subtasks"
            >
              <span className="landing-demo-date">拆解目标，让进度更清楚</span>
              <div>
                <CheckCheck size={17} />
                <section>
                  <strong>首页信息结构</strong>
                  <span>WEB-25 · 陈屿</span>
                </section>
                <small>已完成</small>
              </div>
              <div>
                <CircleDot size={17} />
                <section>
                  <strong>首页视觉与页面设计</strong>
                  <span>WEB-26 · 周可</span>
                </section>
                <small>进行中</small>
              </div>
              <p>子任务分别推进，父任务统一验收。</p>
            </div>
          </div>
          <aside className="landing-preview-context" aria-label="示意任务信息">
            <h4>任务上下文</h4>
            <span className="landing-context-label">负责人</span>
            <div className="landing-context-owner">
              <span className="landing-demo-avatar">林</span> 林夏
            </div>
            <span className="landing-context-label">验收标准</span>
            <ul>
              <li>
                <Circle size={11} /> 清楚说明产品价值
              </li>
              <li>
                <Circle size={11} /> 登录与注册入口明确
              </li>
              <li>
                <Circle size={11} /> 适配桌面和手机
              </li>
            </ul>
            <div className="landing-context-subtasks">
              <span>
                子任务 <small>1 / 2</small>
              </span>
              <div className="landing-demo-progress">
                <i />
              </div>
              <p>
                <CheckCheck size={12} /> 首页信息结构
              </p>
              <p>
                <CircleDot size={12} /> 页面设计
              </p>
            </div>
          </aside>
        </div>
      </section>
      <div className="landing-preview-caption">
        <span className="landing-caption-line" />
        <MessagesSquare size={13} /> 新成员加入，前面的讨论也在。
        <span className="landing-caption-line" />
      </div>
    </div>
  );
}
