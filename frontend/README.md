# AI Chief Assistant — Frontend

Vue 3 dashboard for the AI Chief of Staff assistant: message inbox, contacts, tasks, analytics, and system health.

## Local development

```bash
cp .env.example .env
npm install
npm run dev
```

Dashboard: `http://localhost:5173`

## Docker

```bash
docker build -t ai-chief-assistant-frontend .
docker run -p 8082:80 ai-chief-assistant-frontend
```

Nginx proxies `/api`, `/ws`, and `/swagger-ui` to the backend container.
