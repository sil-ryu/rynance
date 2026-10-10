export default function Home() {
  return (
    <main className="plate">
      <h1>Rynance</h1>
      <div className="divider">── ◆ ──</div>
      <p>
        API server for the Rynance Android app. Health check: <code>/api/v1/health</code>.
      </p>
      <p>
        The contract lives in <code>docs/API.md</code>.
      </p>
    </main>
  );
}
