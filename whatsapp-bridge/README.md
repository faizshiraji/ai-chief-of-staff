# WhatsApp Bridge — whatsapp-web.js

whatsapp-web.js ব্যবহার করে তোমার personal WhatsApp number কে
AI Chief of Staff এর সাথে connect করে।

**সম্পূর্ণ বিনামূল্যে — কোনো API key বা subscription লাগবে না।**

---

## How it works

```
তোমার WhatsApp
      │
      ▼
whatsapp-web.js  ◄── Puppeteer (headless Chrome) দিয়ে WA Web চালায়
      │
      │  POST /api/webhook/whatsapp
      ▼
Spring Boot ──► ClaudeService ──► AI Analysis ──► Vue Dashboard
```

---

## Setup

### Step 1 — Install

```bash
cd whatsapp-bridge/
npm install
```

> ⚠️ প্রথমবার `npm install` এ Puppeteer/Chromium download হবে (~170MB) — একটু সময় লাগবে।

### Step 2 — Run

```bash
node index.js
```

Terminal এ এরকম দেখাবে:
```
[Bridge] Web UI running at http://localhost:3000
[Bridge] Starting WhatsApp client...
[WhatsApp] QR code ready — scan with your phone:
█████████████
█ ▄▄▄▄▄ █▀ █
...
অথবা browser এ যাও: http://localhost:3000
```

### Step 3 — QR Scan

দুটো উপায়ে QR scan করতে পারো:

**Terminal এ** — সরাসরি terminal এ ASCII QR দেখাবে।

**Browser এ** — `http://localhost:3000` এ গেলে সুন্দর QR image দেখাবে।

তারপর:
1. WhatsApp খোলো (mobile)
2. Settings → Linked Devices → Link a Device
3. QR scan করো

### Step 4 — Verify

Connected হলে terminal এ দেখাবে:
```
[WhatsApp] ✅ Connected as: Clufe (+880171XXXXXXX)
```

Browser এ গেলে দেখাবে:
```
✅ WhatsApp Connected
Logged in as: Clufe (8801711XXXXXX)
```

---

## Spring Boot controller

`WhatsAppWebhookController.java` ফাইলটা Spring Boot project এ copy করো:
```
backend/src/main/java/com/stardust/assistant/connector/WhatsAppWebhookController.java
```
(পুরনো WATI version টা replace করো)

---

## Environment variables (optional)

```bash
# Default values — পরিবর্তন করতে চাইলে
SPRING_BOOT_URL=http://localhost:8080   # Spring Boot এর address
BRIDGE_PORT=3000                         # Bridge web UI port
```

Custom URL দিয়ে run করতে:
```bash
SPRING_BOOT_URL=http://192.168.1.100:8080 node index.js
```

---

## Session persistence

প্রথমবার QR scan করলে `./session/` folder এ session save হয়।
পরের বার `node index.js` চালালে **আর QR scan লাগবে না** — automatically reconnect হবে।

Session delete করতে চাইলে:
```bash
rm -rf ./session/
```

---

## Production এ চালানো (PM2)

```bash
npm install -g pm2
pm2 start index.js --name whatsapp-bridge
pm2 save
pm2 startup   # system boot এ auto-start
```

---

## Limitations

- Personal WhatsApp number শুধু একটা device এ linked থাকতে পারে।
  তুমি phone এ WhatsApp use করতে পারবে, কিন্তু WhatsApp Web এ অন্য device login থাকলে এটা disconnect হবে।
- whatsapp-web.js unofficial — WhatsApp update হলে মাঝে মাঝে কাজ নাও করতে পারে।
  তবে community active, সাধারণত ১-২ দিনের মধ্যে fix আসে।
- শুধু text message forward করা হয়। Image/audio/video এর ক্ষেত্রে শুধু sender এর
  নাম log হয়, content skip হয়।
