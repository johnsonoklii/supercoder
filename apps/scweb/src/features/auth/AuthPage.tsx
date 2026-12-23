import type { SubmitEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import {
  ArrowLeft,
  Check,
  Layers3,
  MessagesSquare,
  Network,
} from "lucide-react";
import { api, resetCsrf } from "../../shared/api";
import type { Profile } from "../../shared/types";
import { ErrorNotice, Field, Submit } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { getAuthDestination } from "./redirect";

export function AuthPage({ register }: { register: boolean }) {
  const client = useQueryClient();
  const location = useLocation();
  const navigate = useNavigate();
  const action = useAction();
  const destination = getAuthDestination(location.search);
  const switchPath = `${register ? "/login" : "/register"}${location.search}`;

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const values = Object.fromEntries(new FormData(event.currentTarget));
    await action.run(async () => {
      const profile = await api<Profile>(
        register ? "/auth/register" : "/auth/login",
        "POST",
        values,
      );
      resetCsrf();
      await client.cancelQueries({ queryKey: ["session"] });
      client.setQueryData(["session"], profile);
      navigate(destination, { replace: true });
    });
  }

  return (
    <div className="account-entry">
      <header className="account-entry-header">
        <Link className="landing-logo" to="/" aria-label="Supercoder 首页">
          <span className="wordmark">
            supercoder<span>.</span>
          </span>
        </Link>
        <Link className="account-back" to="/">
          <ArrowLeft size={15} /> 返回首页
        </Link>
      </header>
      <main className="account-entry-main">
        <section
          className="account-story"
          aria-labelledby="account-story-title"
        >
          <span className="landing-kicker">
            <span /> 一个团队，一个共同的上下文
          </span>
          <h2 id="account-story-title">
            好的协作，
            <br />
            从连接开始。
          </h2>
          <p>
            连接伙伴、目标和每一次讨论。
            <br />
            让工作有条理，让交接有依据。
          </p>
          <div className="account-story-diagram" aria-hidden="true">
            <div>
              <Layers3 size={21} />
              <span>项目空间</span>
              <small>让工作各就其位</small>
            </div>
            <i />
            <div>
              <Network size={21} />
              <span>任务协作</span>
              <small>让目标清楚可见</small>
            </div>
            <i />
            <div>
              <MessagesSquare size={21} />
              <span>共享讨论</span>
              <small>让上下文持续积累</small>
            </div>
          </div>
          <span className="account-story-note">
            <Check size={14} /> 为开发团队构建的协作工作台
          </span>
        </section>
        <section
          className="account-form-panel"
          aria-labelledby="account-form-title"
        >
          <div className="account-form-heading">
            <span className="landing-overline">
              {register ? "开启团队协作" : "回到你的工作空间"}
            </span>
            <h1 id="account-form-title">
              {register ? "创建你的账号" : "欢迎回来"}
            </h1>
            <p>
              {destination.startsWith("/invite/")
                ? "登录或注册后，继续接受团队邀请。"
                : register
                  ? "从这里开始，和团队一起把想法落地。"
                  : "继续你的项目，与团队接着向前。"}
            </p>
          </div>
          <form onSubmit={submit} aria-busy={action.pending}>
            <fieldset disabled={action.pending}>
              {register && (
                <Field label="你的名字">
                  <input
                    name="displayName"
                    autoComplete="name"
                    placeholder="大家怎么称呼你"
                    maxLength={80}
                    required
                  />
                </Field>
              )}
              <Field label="邮箱">
                <input
                  name="email"
                  type="email"
                  autoComplete="email"
                  placeholder="you@example.com"
                  maxLength={254}
                  required
                />
              </Field>
              <Field
                label="密码"
                hint={register ? "至少 10 个字符，不超过 72 字节" : undefined}
              >
                <input
                  name="password"
                  type="password"
                  minLength={register ? 10 : undefined}
                  maxLength={72}
                  placeholder={register ? "设置一个安全的密码" : "输入你的密码"}
                  autoComplete={register ? "new-password" : "current-password"}
                  required
                />
              </Field>
              <ErrorNotice error={action.error} />
              <Submit pending={action.pending}>
                {register ? "创建账号" : "登录工作空间"}
              </Submit>
            </fieldset>
          </form>
          <p className="account-switch">
            {register ? "已经有账号？" : "还没有账号？"}{" "}
            <Link to={switchPath}>{register ? "直接登录" : "创建账号"}</Link>
          </p>
        </section>
      </main>
      <footer className="account-entry-footer">
        项目有序 · 讨论留存 · 协作持续
      </footer>
    </div>
  );
}
