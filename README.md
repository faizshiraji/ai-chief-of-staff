# AI Chief of Staff
Personal AI assistant for Stardust Telecom — monitors Exchange email + WhatsApp,
analyzes messages with Claude API, suggests actions based on contact priorities.

---

## Architecture Overview

```
Exchange (every 60s) ──┐
                        ├──► MessageProcessor ──► ClaudeService (Haiku/Sonnet) ──► WebSocket ──► Vue.js
WhatsApp (webhook) ────┘                                                          └──► Push Notification
```

### Cost optimization strategy
| Technique           | Saving | How |
|---------------------|--------|-----|
| Prompt caching      | 90%    | Contact list cached for 5 min — sent once, reused for all messages |
| Haiku routing       | 70–80% | P2/P3 messages use Haiku ($0.001/call) instead of Sonnet ($0.010/call) |
| Batch API           | 50%    | Low-priority emails processed in batch (not real-time) |
| Content trimming    | 30%    | Email body trimmed to 500 chars before sending to Claude |

**Estimated monthly cost: $3–8 (BDT 360–960)**

---

## Tech Stack
- **Backend**: Spring Boot 3.2, Java 17
- **Frontend**: Vue 3 + Pinia + Vite
- **Database**: MySQL 8
- **Cache/Dedup**: Redis
- **Email**: Microsoft Exchange / Outlook via Microsoft Graph (OAuth 2.0)
- **WhatsApp**: WATI (paid, ~$49/mo) OR whatsapp-web.js (free, unofficial)
- **Push notifications**: Firebase FCM
- **AI**: Claude API (Anthropic)

---

## Setup Guide

### 1. Prerequisites
```bash
# Required
- Java 17+
- Node.js 20+
- MySQL 8+
- Redis 7+
```

### 2. Microsoft Exchange Setup (faiz.shiraji@cg-bd.com)

Your official Exchange mailbox is connected via **Microsoft Graph API**.

**Step 1 — Register an Azure AD app**

1. Go to [Azure Portal](https://portal.azure.com) → **Microsoft Entra ID** → **App registrations** → **New registration**
2. Name: `AI Chief of Staff`
3. Supported account types: **Accounts in this organizational directory only** (for cg-bd.com)
4. Redirect URI: **Web** → `http://localhost:8080/api/oauth/exchange/callback`
5. After creation, copy the **Application (client) ID** and **Directory (tenant) ID**

**Step 2 — Add API permissions**

1. App → **API permissions** → **Add a permission** → **Microsoft Graph** → **Delegated permissions**
2. Add: `Mail.Read`, `User.Read`, `offline_access`
3. Click **Grant admin consent** (your IT admin may need to do this for cg-bd.com)

**Step 3 — Configure backend**

Edit `backend/src/main/resources/application.properties`:

```properties
exchange.tenant-id=your-cg-bd-tenant-id
exchange.client-id=your-azure-app-client-id
exchange.user-email=faiz.shiraji@cg-bd.com
```

**Step 4 — Connect your mailbox**

```bash
cd backend/
mvn spring-boot:run
# Open in browser:
open http://localhost:8080/api/oauth/exchange/authorize
```

Sign in with `faiz.shiraji@cg-bd.com`. After consent, the app polls your inbox **every 60 seconds** and processes all unread messages automatically. Tokens are saved to `./tokens/exchange/` so you only sign in once.

Check connection status: `GET http://localhost:8080/api/oauth/exchange/status`

### 3. WhatsApp Setup

**Option A: WATI (Recommended, official)**
1. Sign up at https://wati.io (~$49/month)
2. Connect your WhatsApp Business number
3. Set webhook URL: `https://your-domain.com/api/webhook/whatsapp`
4. Add token to `application.properties`

**Option B: whatsapp-web.js (Free, unofficial)**
```bash
# Install Node.js bridge service
cd whatsapp-bridge/
npm install
node index.js
# Scan QR code with your WhatsApp
# Bridge will POST to http://localhost:8080/api/webhook/whatsapp
```
> ⚠️ Unofficial — may break with WhatsApp updates. Use for personal use only.

### 4. Claude API Key
1. Go to https://console.anthropic.com
2. Create API key
3. Add to `application.properties`:
   ```
   claude.api.key=sk-ant-your-key-here
   ```

### 5. Database Setup (MySQL)
MySQL must be running on `localhost:3306`. The database is created automatically on first run.

```sql
-- Optional: create manually if needed
CREATE DATABASE ai_assistant CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Default connection in `application.properties` (database `ai_assistant` is auto-created):

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/ai_assistant?createDatabaseIfNotExist=true...
```

Copy `application-local.properties.example` → `application-local.properties` and set your MySQL credentials:

```properties
spring.datasource.username=root
spring.datasource.password=your_mysql_password
```

The `local` profile is active by default for development.

Seed your contacts after first run:
INSERT INTO contacts (name, email, phone, priority, role, relationship, tags) VALUES
('Karim Ahmed',   'karim@stardust.com', '+8801711000001', 1, 'Senior Manager', 'boss',   'pricing,strategy,amc'),
('Shahidul Islam','shahidul@client.com', '+8801711000002', 2, 'Stakeholder',    'client', 'feedback,ccl,pilot'),
('Mustakim Rahman','mustakim@stardust.com','+8801711000003',2,'Business Analyst','team', 'devops,ba,ccl'),
('Burhan Uddin',  'burhan@stardust.com', '+8801711000004', 3, 'Team Member',    'team',   'sprint,development'),
('Rahim',         'rahim@stardust.com',  '+8801711000005', 3, 'Finance Analyst', 'team',  'finance,pricing,amc');
```

### 6. Run the Application

**Backend:**
```bash
cd backend/
mvn spring-boot:run
```

**Frontend:**
```bash
cd frontend/
npm install
npm run dev
# Open: http://localhost:5173
```

---

## Project Structure
```
ai-chief-of-staff/
├── backend/
│   └── src/main/java/com/stardust/assistant/
│       ├── connector/
│       │   ├── exchange/
│       │   │   ├── ExchangeConnector.java   ← polls Exchange inbox every 60s
│       │   │   ├── ExchangeAuthService.java   ← OAuth + token refresh
│       │   │   └── ExchangeOAuthController.java ← /api/oauth/exchange/*
│       │   ├── WhatsAppWebhookController.java ← receives WA messages
│       │   └── MessageProcessor.java      ← routes to Claude
│       ├── ai/
│       │   └── ClaudeService.java         ← Haiku/Sonnet routing + caching
│       ├── contact/
│       │   ├── Contact.java               ← entity with priority + tags
│       │   └── ContactRepository.java
│       ├── task/
│       │   └── TaskService.java           ← creates tasks + reminders
│       ├── notification/
│       │   └── PushNotificationService.java
│       └── dto/
│           ├── IncomingMessage.java
│           └── AiAnalysisResult.java
│
└── frontend/
    └── src/
        ├── stores/
        │   └── assistantStore.js          ← Pinia store + WebSocket
        ├── views/
        │   ├── InboxView.vue              ← main dashboard
        │   ├── TasksView.vue
│       ├── ContactsView.vue
        │   └── CostView.vue
        └── api/
            └── client.js                  ← Axios instance
```

---

## API Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| GET    | /api/messages | All analyzed messages |
| GET    | /api/tasks | Active tasks |
| POST   | /api/tasks/approve | Approve AI suggestion → create task |
| GET    | /api/contacts | Contact list with priorities |
| POST   | /api/contacts | Add new contact |
| GET    | /api/cost/stats | Today's API usage + cost |
| POST   | /api/webhook/whatsapp | WhatsApp webhook (WATI) |
| WS     | /ws → /topic/new-analysis | Real-time AI analysis push |

---

## Phase Roadmap
- [x] Phase 1 — Claude integration + contact priority routing
- [x] Phase 2 — Exchange / Outlook connector (Microsoft Graph)
- [x] Phase 3 — WhatsApp webhook
- [x] Phase 4 — Vue.js dashboard + WebSocket
- [ ] Phase 5 — Mobile push notifications (FCM)
- [ ] Phase 6 — Microsoft Teams / Outlook connector
- [ ] Phase 7 — Meeting scheduling (Google Calendar API)
