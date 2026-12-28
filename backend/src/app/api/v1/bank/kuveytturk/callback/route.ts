import { ApiError } from "@/server/errors";
import { completeConnect } from "@/server/services/kuveytturkConnect";

/** The bank redirects the user's browser here, so this answers with a page, not JSON. */
export async function GET(req: Request) {
  const q = new URL(req.url).searchParams;
  const error = q.get("error");
  const code = q.get("code");
  const state = q.get("state");

  if (error) return page("Not connected", error === "access_denied" ? "You declined access. Nothing was linked." : `The bank returned: ${error}`, false);
  if (!code || !state) return page("Not connected", "The bank response was missing its code. Start again from the app.", false);

  try {
    const link = await completeConnect(code, state);
    return page("Connected", `Kuveyt Türk account ${link.ibanMasked} is linked. Go back to Rynance and tap Sync.`, true);
  } catch (e) {
    const message = e instanceof ApiError ? e.message : "Something went wrong while linking your bank.";
    if (!(e instanceof ApiError)) console.error(e);
    return page("Not connected", message, false);
  }
}

const escape = (s: string) => s.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);

function page(title: string, message: string, ok: boolean): Response {
  const html = `<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>Rynance · ${escape(title)}</title>
<link rel="stylesheet" href="/callback.css"></head>
<body><main class="plate"><h1 class="${ok ? "ok" : "bad"}">${escape(title)}</h1><div class="divider">── ◆ ──</div>
<p>${escape(message)}</p><p class="hint">You can close this tab.</p></main></body></html>`;
  return new Response(html, { status: ok ? 200 : 400, headers: { "content-type": "text/html; charset=utf-8" } });
}
