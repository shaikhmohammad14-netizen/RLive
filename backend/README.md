# RLive Cross-Device Community GPS Backend (Optional, Free Tier)

RLive never fakes cross-device sharing. By default, when no backend URL is configured, voluntary GPS pings remain strictly **on-device only**.

To enable real cross-device passenger GPS sharing across Android devices:

1. Install Wrangler: `npm install -g wrangler`
2. Create a KV namespace: `wrangler kv namespace create RLIVE_PINGS`
3. Paste the returned `id` into `wrangler.toml`.
4. Deploy: `wrangler deploy`
5. Paste the printed `https://rlive-community-gps.<your-subdomain>.workers.dev` URL into **RLive → Settings → Cross-Device GPS Backend** (or pass `-PrliveBackendUrl=https://...` when building).

### API Contract
- `POST /v1/pings` — validates Mumbai bounds, accuracy (`<= 150m`), observation age (`<= 120s`), stores anonymized record with **15-minute TTL** (`expirationTtl: 900`).
- `GET /v1/pings?sinceMs=<epoch>&line=<WR|CR|...>` — returns fresh valid cross-device observations.
