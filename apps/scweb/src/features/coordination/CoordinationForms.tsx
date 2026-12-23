import { useRef } from "react";
import type { ReactNode, SubmitEvent } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api } from "../../shared/api";
import { ErrorNotice, Field, Submit } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import type { Baseline, CoordinationRoom, ChildCoordination } from "./queries";
import { refreshCoordination } from "./queries";

function ActionForm({
  path,
  values,
  onDone,
  children,
  label = "确认提交",
}: {
  path: string;
  values?: Record<string, unknown>;
  onDone: () => void;
  children: ReactNode;
  label?: string;
}) {
  const client = useQueryClient();
  const action = useAction();
  const outgoing = useRef<{ signature: string; id: string } | null>(null);
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const fields = Object.fromEntries(new FormData(event.currentTarget));
    const body = { ...fields, ...values };
    const signature = JSON.stringify(body);
    outgoing.current =
      outgoing.current?.signature === signature
        ? outgoing.current
        : { signature, id: crypto.randomUUID() };
    await action.run(async () => {
      await api(path, "POST", { ...body, requestId: outgoing.current!.id });
      await refreshCoordination(client);
      onDone();
    });
  }
  return (
    <form onSubmit={submit}>
      <fieldset disabled={action.pending} className="coordination-fieldset">
        {children}
      </fieldset>
      <ErrorNotice error={action.error} />
      <div className="form-actions">
        <Submit pending={action.pending}>{label}</Submit>
      </div>
    </form>
  );
}

export function RequestTaskForm({
  room,
  onDone,
}: {
  room: CoordinationRoom;
  onDone: () => void;
}) {
  return (
    <ActionForm
      path={`/coordination/${room.id}/requests`}
      values={{ revision: room.revision }}
      onDone={onDone}
      label="发送协作邀请"
    >
      <p className="muted">
        由目标负责人接受，创建独立开发任务或关联其已有任务；接受后可查看本主任务的全部共同会话。
      </p>
      <div className="form-grid">
        <Field label="目标项目标识">
          <input
            name="projectKey"
            required
            maxLength={12}
            placeholder="如 MARKETING"
          />
        </Field>
        <Field label="目标负责人邮箱">
          <input name="ownerEmail" type="email" required maxLength={254} />
        </Field>
      </div>
      <Field label="子任务标题">
        <input name="title" required maxLength={200} />
      </Field>
      <Field label="需要交付的内容">
        <textarea name="brief" required rows={5} maxLength={10000} />
      </Field>
    </ActionForm>
  );
}

export function BaselineForm({
  room,
  onDone,
}: {
  room: CoordinationRoom;
  onDone: () => void;
}) {
  const previous = room.baselines[0]?.baseline;
  return (
    <ActionForm
      path={`/coordination/${room.id}/baselines`}
      values={{ revision: room.revision }}
      onDone={onDone}
      label="发起新版本确认"
    >
      <p className="muted">
        保存为 V{room.revision + 1}
        ，需主负责人及全部有效子任务负责人重新确认。已确认版本保持不变。
      </p>
      <Field label="共同需求与交付范围">
        <textarea
          name="requirements"
          required
          maxLength={20000}
          rows={5}
          defaultValue={previous?.requirements ?? room.description}
        />
      </Field>
      <Field label="接口协议与协作约定">
        <textarea
          name="protocol"
          required
          maxLength={20000}
          rows={6}
          defaultValue={previous?.protocol}
          placeholder="接口、数据结构、错误码、幂等、超时与交付分工…"
        />
      </Field>
      <Field label="整体验收标准">
        <textarea
          name="acceptance"
          required
          maxLength={10000}
          rows={4}
          defaultValue={previous?.acceptance ?? room.acceptance}
        />
      </Field>
    </ActionForm>
  );
}

export function BaselineContent({ baseline }: { baseline: Baseline }) {
  return (
    <div className="coordination-baseline-content">
      <h3>共同需求与交付范围</h3>
      <p>{baseline.requirements}</p>
      <h3>接口协议与协作约定</h3>
      <p>{baseline.protocol}</p>
      <h3>整体验收标准</h3>
      <p>{baseline.acceptance}</p>
    </div>
  );
}

export function DeliveryForm({
  issueId,
  context,
  onDone,
}: {
  issueId: string;
  context: ChildCoordination;
  onDone: () => void;
}) {
  return (
    <ActionForm
      path={`/issues/${issueId}/coordination/deliveries`}
      values={{ revision: context.publishedRevision }}
      onDone={onDone}
      label="发布交付至主任务"
    >
      <p className="muted">
        交付按方案 V{context.publishedRevision}{" "}
        保存并共享给主任务参与者。请勿包含密钥或仅限项目内部的信息。
      </p>
      <Field label="交付总结">
        <textarea name="summary" required rows={4} maxLength={10000} />
      </Field>
      <Field
        label="交付提交 SHA"
        hint="填写完整的 40 或 64 位提交 SHA，本期由人核验真实性。"
      >
        <input
          name="commitSha"
          required
          pattern="[a-fA-F0-9]{40}|[a-fA-F0-9]{64}"
          maxLength={64}
        />
      </Field>
      <Field label="测试结果与风险">
        <textarea
          name="testReport"
          required
          rows={5}
          maxLength={10000}
          placeholder="执行的测试、结果、证据链接、联调说明及剩余风险…"
        />
      </Field>
    </ActionForm>
  );
}

export function AcceptInvitationForm({
  requestId,
  onDone,
}: {
  requestId: string;
  onDone: () => void;
}) {
  return (
    <ActionForm
      path={`/coordination-requests/${requestId}/accept`}
      onDone={onDone}
      label="接受并加入共同会话"
    >
      <p className="muted">
        接受后，你将加入主任务共同会话，可阅读已有共同讨论与方案。不会获得源项目或兄弟子任务的内部权限。
      </p>
      <Field
        label="关联已有任务 ID（选填）"
        hint="留空自动创建开发任务，指定你为负责人。已有任务须由你负责、未开始、无父子关系且属于邀请的目标项目。"
      >
        <input name="existingIssueId" maxLength={36} />
      </Field>
    </ActionForm>
  );
}
