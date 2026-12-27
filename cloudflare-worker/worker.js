export default {
  async fetch(request, env) {
    const cors = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization",
    };
    const json = (data, status=200) => new Response(JSON.stringify(data), {
      status, headers: { ...cors, "Content-Type": "application/json; charset=utf-8" }
    });
    if (request.method === "OPTIONS") return new Response(null, { headers: cors });
    const url = new URL(request.url);
    if (url.pathname === "/health") return json({ ok: true, service: "Azalia", ai: !!env.AI });
    if (url.pathname !== "/v1/chat/completions") return json({ error: "Not found" }, 404);
    if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);

    // Fail closed: never expose the AI endpoint when its access secret is missing.
    if (!env.AZALIA_ACCESS_TOKEN) {
      return json({ error: "Server access token is not configured" }, 503);
    }
    const supplied = request.headers.get("Authorization") || "";
    if (supplied !== `Bearer ${env.AZALIA_ACCESS_TOKEN}`) {
      return json({ error: "Unauthorized" }, 401);
    }

    if (!env.AI) return json({ error: "AI binding is not configured" }, 503);
    try {
      const body = await request.json();
      const messages = Array.isArray(body.messages) ? body.messages : [];
      if (!messages.length) return json({ error: "messages is required" }, 400);
      const safeMessages = messages.slice(-24).map(m => ({
        role: ["system","user","assistant"].includes(m.role) ? m.role : "user",
        content: String(m.content ?? "").slice(0, 12000)
      }));
      const model = typeof body.model === "string" && body.model.startsWith("@cf/")
        ? body.model
        : "@cf/zai-org/glm-4.7-flash";
      const result = await env.AI.run(model, {
        messages: safeMessages,
        max_tokens: Math.min(Number(body.max_tokens) || 700, 1200),
        temperature: 0.7
      });
      const answer = result.response || result.choices?.[0]?.message?.content || "";
      if (!answer) return json({ error: "The model returned an empty answer" }, 502);
      return json({
        id: "azalia-" + Date.now(),
        object: "chat.completion",
        choices: [{ index: 0, message: { role: "assistant", content: answer }, finish_reason: "stop" }]
      });
    } catch (e) {
      return json({ error: "AI request failed", detail: String(e?.message || e).slice(0, 240) }, 502);
    }
  }
};
