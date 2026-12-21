# Skillvexa API
OpenAPI 3.1: https://fayyaz12rajput.github.io/skillvexa-app/openapi.json | Catalog: https://fayyaz12rajput.github.io/skillvexa-app/.well-known/api-catalog | ARD: https://fayyaz12rajput.github.io/skillvexa-app/.well-known/ard.json

## AI Tutor
`POST https://skillvexa-ai-tutor.mfayyazrajput1.workers.dev/`
```bash
curl -X POST https://skillvexa-ai-tutor.mfayyazrajput1.workers.dev/ -H "Content-Type: application/json" -d '{"question":"What is Python?","courseTitle":"Python for Beginners"}'
```
Response: `{"answer":"..."}` — same language as the question. Rate limited, question max 1000 chars.

## App version
```bash
curl https://fayyaz12rajput.github.io/skillvexa-app/version.json
```
Returns latestVersionCode, minSupportedVersionCode, updateUrl, message.

No live MCP server exists (static GitHub Pages site).
