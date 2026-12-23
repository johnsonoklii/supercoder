import { Link } from "react-router-dom";
import {
  ArrowDown,
  ArrowRight,
  Check,
  CheckCheck,
  Layers3,
  ListTodo,
  MessageSquare,
  MessagesSquare,
  Network,
  Users,
} from "lucide-react";
import { WorkspacePreview } from "./WorkspacePreview";

function scrollToSection(id: string) {
  document.getElementById(id)?.scrollIntoView({
    behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches
      ? "instant"
      : "smooth",
    block: "start",
  });
}

export function HomePage({ signedIn }: { signedIn: boolean }) {
  const startPath = signedIn ? "/spaces" : "/register";

  return (
    <div className="landing">
      <a
        className="landing-skip"
        href="#landing-main"
        onClick={(event) => {
          event.preventDefault();
          document.getElementById("landing-main")?.focus();
        }}
      >
        跳至主要内容
      </a>
      <header className="landing-nav landing-container">
        <Link to="/" className="landing-logo" aria-label="Supercoder 首页">
          <span className="wordmark">
            supercoder<span>.</span>
          </span>
        </Link>
        <nav aria-label="首页导航">
          <button onClick={() => scrollToSection("product")}>产品概览</button>
          <button onClick={() => scrollToSection("workflow")}>协作流程</button>
        </nav>
        <div className="landing-nav-actions">
          {signedIn ? (
            <Link className="landing-button landing-button-small" to="/spaces">
              进入工作空间 <ArrowRight size={15} />
            </Link>
          ) : (
            <>
              <Link className="landing-login" to="/login">
                登录
              </Link>
              <Link
                className="landing-button landing-button-small"
                to="/register"
              >
                开始使用 <ArrowRight size={15} />
              </Link>
            </>
          )}
        </div>
      </header>

      <main id="landing-main" tabIndex={-1}>
        <section
          className="landing-hero landing-container"
          aria-labelledby="hero-title"
        >
          <div className="landing-hero-copy">
            <div className="landing-kicker">
              <span /> 为开发团队而建
            </div>
            <h1 id="hero-title">
              团队同频，
              <br />
              <span>开发向前。</span>
            </h1>
            <p>
              把项目、任务和讨论放在一起。
              <br />
              让每一个决策都有来处，
              <br className="landing-desktop-break" />
              每一次接手都能继续。
            </p>
            <div className="landing-hero-actions">
              <Link className="landing-button" to={startPath}>
                {signedIn ? "进入工作空间" : "创建你的工作空间"}{" "}
                <ArrowRight size={18} />
              </Link>
              <button
                className="landing-text-link"
                onClick={() => scrollToSection("product")}
              >
                看看如何协作 <ArrowDown size={16} />
              </button>
            </div>
            <div className="landing-hero-note">
              <span>
                <Check size={14} /> 任务驱动
              </span>
              <span>
                <Check size={14} /> 讨论留存
              </span>
              <span>
                <Check size={14} /> 团队共享
              </span>
            </div>
          </div>
          <WorkspacePreview />
        </section>

        <section
          id="product"
          className="landing-product landing-container"
          aria-labelledby="product-title"
        >
          <div className="landing-section-heading">
            <div>
              <span className="landing-overline">少一点切换，多一点推进</span>
              <h2 id="product-title">事情在推进，上下文也在积累。</h2>
            </div>
            <p>
              从团队到项目，从任务到讨论，
              <br />
              找到工作，也找到工作的来龙去脉。
            </p>
          </div>
          <div className="landing-features">
            <article>
              <div className="landing-feature-icon">
                <Layers3 size={23} />
              </div>
              <span className="landing-feature-index">01 / 组织协作</span>
              <h3>每个项目，都有自己的空间</h3>
              <p>
                为团队创建工作空间，按项目组织成员与任务。职责和访问范围清楚，协作从一开始就有序。
              </p>
              <div className="landing-feature-detail">
                <Users size={15} /> 工作空间 → 项目 → 成员
              </div>
            </article>
            <article>
              <div className="landing-feature-icon">
                <ListTodo size={23} />
              </div>
              <span className="landing-feature-index">02 / 推进任务</span>
              <h3>把大目标，变成明确的下一步</h3>
              <p>
                创建任务、明确负责人，再拆分一层子任务。状态、进展与验收集中可见，每一步都有着落。
              </p>
              <div className="landing-feature-detail">
                <CheckCheck size={15} /> 任务 → 子任务 → 验收
              </div>
            </article>
            <article>
              <div className="landing-feature-icon">
                <MessagesSquare size={23} />
              </div>
              <span className="landing-feature-index">03 / 沉淀上下文</span>
              <h3>换个人接手，也能接着往下做</h3>
              <p>
                每个任务都有自己的讨论空间。方案、决策和交接记录随任务保存，新加入的成员也能了解前因后果。
              </p>
              <div className="landing-feature-detail">
                <MessageSquare size={15} /> 围绕任务讨论，跟随任务留存
              </div>
            </article>
          </div>
        </section>

        <section
          id="workflow"
          className="landing-workflow landing-container"
          aria-labelledby="workflow-title"
        >
          <div className="landing-workflow-intro">
            <span className="landing-overline">从想法，到一起完成</span>
            <h2 id="workflow-title">一个清晰的协作起点。</h2>
            <p>
              先把人和事情连接起来，
              <br />
              再一起把事情做好。
            </p>
            <Link className="landing-text-link" to={startPath}>
              开始第一次协作 <ArrowRight size={17} />
            </Link>
          </div>
          <ol className="landing-steps">
            <li>
              <span>01</span>
              <div>
                <h3>建空间，邀成员</h3>
                <p>创建工作空间和项目，邀请一起工作的伙伴。</p>
              </div>
              <Users size={21} />
            </li>
            <li>
              <span>02</span>
              <div>
                <h3>定目标，拆任务</h3>
                <p>说清楚要做什么、谁来负责，以及怎样算完成。</p>
              </div>
              <Network size={21} />
            </li>
            <li>
              <span>03</span>
              <div>
                <h3>在任务里讨论，一起交付</h3>
                <p>记录进展、保留决策，完成子任务后统一验收。</p>
              </div>
              <CheckCheck size={21} />
            </li>
          </ol>
        </section>

        <section
          className="landing-closing landing-container"
          aria-label="开始使用"
        >
          <div>
            <span className="landing-kicker">
              <span /> 下一次协作，从这里开始
            </span>
            <h2>给团队一个共同的工作空间。</h2>
          </div>
          <Link className="landing-button" to={startPath}>
            {signedIn ? "进入工作空间" : "创建账号，开始协作"}{" "}
            <ArrowRight size={18} />
          </Link>
        </section>
      </main>

      <footer className="landing-footer landing-container">
        <Link to="/" className="landing-logo">
          <span className="wordmark">
            supercoder<span>.</span>
          </span>
        </Link>
        <span>让协作有上下文，让开发持续向前。</span>
        <span className="landing-edition">基础协作版</span>
      </footer>
    </div>
  );
}
