// Minimal Cloudflare Worker cross-device GPS backend for RLive v1.2.0
// Free tier compatible. Bind a KV namespace named RLIVE_PINGS.
// Rejects non-Mumbai fixes, inaccurate fixes (>150m), stale fixes (>2m),
// and auto-expires every observation after 15 minutes (expirationTtl: 900).

const TTL_SEC = 900;
const MAX_ACC_M = 150;
const MAX_AGE_MS = 120_000;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const cors = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    };

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: cors });
    }

    if (url.pathname === "/v1/pings" && request.method === "POST") {
      let body;
      try {
        body = await request.json();
      } catch {
        return json({ error: "Invalid JSON" }, 400, cors);
      }

      const now = Date.now();
      const { sessionHash, lineId, trainNumber, nearestStationId, nearestStationName, lat, lon, accuracyMeters, reportedAtMs } = body || {};

      if (!sessionHash || !lineId || typeof lat !== "number" || typeof lon !== "number") {
        return json({ error: "Missing required fields" }, 400, cors);
      }
      if (typeof accuracyMeters !== "number" || accuracyMeters <= 0 || accuracyMeters > MAX_ACC_M) {
        return json({ error: "Accuracy rejected (>150m)" }, 422, cors);
      }
      if (lat < 18.70 || lat > 20.12 || lon < 72.70 || lon > 73.55) {
        return json({ error: "Outside Mumbai region" }, 422, cors);
      }
      if (typeof reportedAtMs !== "number" || Math.abs(now - reportedAtMs) > MAX_AGE_MS) {
        return json({ error: "Observation too stale or skewed" }, 422, cors);
      }

      const key = `ping:${lineId}:${String(sessionHash).slice(0, 16)}:${now}`;
      const record = {
        sessionHash: String(sessionHash).slice(0, 16),
        lineId: String(lineId).slice(0, 8),
        trainNumber: trainNumber ? String(trainNumber).slice(0, 16) : null,
        nearestStationId: String(nearestStationId || "").slice(0, 16),
        nearestStationName: String(nearestStationName || "").slice(0, 64),
        lat,
        lon,
        accuracyMeters,
        reportedAtMs,
        fromRemoteBackend: true,
      };
      await env.RLIVE_PINGS.put(key, JSON.stringify(record), { expirationTtl: TTL_SEC });
      return json({ ok: true }, 201, cors);
    }

    if (url.pathname === "/v1/pings" && request.method === "GET") {
      const sinceMs = Number(url.searchParams.get("sinceMs") || Date.now() - TTL_SEC * 1000);
      const line = url.searchParams.get("line");
      const prefix = line && line !== "ALL" ? `ping:${line}:` : "ping:";
      const listed = await env.RLIVE_PINGS.list({ prefix, limit: 100 });
      const pings = [];
      for (const k of listed.keys) {
        const raw = await env.RLIVE_PINGS.get(k.name);
        if (!raw) continue;
        try {
          const obj = JSON.parse(raw);
          if (obj.reportedAtMs >= sinceMs) pings.push(obj);
        } catch {}
      }
      pings.sort((a, b) => b.reportedAtMs - a.reportedAtMs);
      return json({ pings: pings.slice(0, 60) }, 200, cors);
    }

    return json({ status: "ok", service: "rlive-community-gps", endpoints: ["/v1/pings"] }, 200, cors);
  },
};

function json(data, status, headers) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json", ...headers },
  });
}
