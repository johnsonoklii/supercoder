import "./startup.css";

export function StartupScreen() {
  return (
    <main
      className="startup-screen"
      role="status"
      aria-label="正在准备工作台"
      aria-busy="true"
    >
      <div className="startup-progress" aria-hidden="true">
        <span />
      </div>
    </main>
  );
}
