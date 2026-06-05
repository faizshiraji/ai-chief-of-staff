const { Client, LocalAuth } = require('whatsapp-web.js');
const qrcode = require('qrcode-terminal');
const QRCode = require('qrcode');
const axios = require('axios');
const express = require('express');
const fs = require('fs');
const path = require('path');

const SPRING_BOOT_URL = process.env.SPRING_BOOT_URL || 'http://localhost:8080';
const BRIDGE_PORT     = process.env.BRIDGE_PORT     || 3000;
const BRIDGE_SEND_SECRET = process.env.BRIDGE_SEND_SECRET || '';
const SYNC_CHAT_LIMIT = parseInt(process.env.SYNC_CHAT_LIMIT || '20', 10);
const SYNC_MSG_LIMIT  = parseInt(process.env.SYNC_MSG_LIMIT || '25', 10);

const app = express();
app.use(express.json());

let qrCodeDataUrl = null;
let isReady       = false;
let clientInfo    = null;
let startupError  = null;
let initializing  = false;
let syncing       = false;
let messagesSynced = 0;
const processedIds = new Set();

app.get('/', async (req, res) => {
    if (isReady) {
        return res.send(`
            <html><body style="font-family:sans-serif;padding:40px;text-align:center">
                <h2 style="color:#25D366">✅ WhatsApp Connected</h2>
                <p>Logged in as: <strong>${clientInfo?.pushname}</strong> (${clientInfo?.wid?.user})</p>
                <p>Messages synced: <strong>${messagesSynced}</strong></p>
                <p>Forwarding to Spring Boot at <code>${SPRING_BOOT_URL}</code></p>
                <p><a href="/sync">Trigger sync again</a></p>
            </body></html>
        `);
    }
    if (startupError) {
        return res.send(`
            <html><body style="font-family:sans-serif;padding:40px;max-width:560px;margin:0 auto">
                <h2 style="color:#dc2626">WhatsApp client failed to start</h2>
                <p style="background:#fef2f2;padding:12px;border-radius:8px;font-size:14px">${startupError}</p>
                <p>Check internet access to <code>web.whatsapp.com</code>. Retrying…</p>
                <p style="font-size:13px;color:#666">If you see a profile lock error: stop any local <code>node index.js</code>, then restart this container.</p>
                <script>setTimeout(()=>location.reload(), 10000)</script>
            </body></html>
        `);
    }
    if (qrCodeDataUrl) {
        return res.send(`
            <html><body style="font-family:sans-serif;padding:40px;text-align:center">
                <h2>Scan QR to connect WhatsApp</h2>
                <p>Open WhatsApp → Linked Devices → Link a Device</p>
                <img src="${qrCodeDataUrl}" style="width:280px;height:280px" />
                <p style="color:#888;font-size:13px">Page auto-refreshes every 30 seconds</p>
                <script>setTimeout(()=>location.reload(), 30000)</script>
            </body></html>
        `);
    }
    res.send('<html><body style="padding:40px"><h2>Starting WhatsApp client...</h2><script>setTimeout(()=>location.reload(),3000)</script></body></html>');
});

app.get('/status', (req, res) => {
    res.json({
        connected: isReady,
        phone: clientInfo?.wid?.user || null,
        error: startupError,
        syncing,
        messagesSynced,
        springBootUrl: SPRING_BOOT_URL
    });
});

app.get('/sync', async (req, res) => {
    if (!isReady) {
        return res.status(503).json({ error: 'WhatsApp not connected' });
    }
    const count = await syncRecentChats();
    res.json({ success: true, messagesSynced: count });
});

app.post('/send', async (req, res) => {
    if (BRIDGE_SEND_SECRET && req.headers['x-bridge-secret'] !== BRIDGE_SEND_SECRET) {
        return res.status(401).json({ error: 'Unauthorized' });
    }
    if (!isReady) {
        return res.status(503).json({ error: 'WhatsApp not connected' });
    }

    const { phone, text } = req.body || {};
    if (!phone || !text) {
        return res.status(400).json({ error: 'phone and text required' });
    }

    try {
        const digits = String(phone).replace(/\D/g, '');
        const chatId = `${digits}@c.us`;
        await client.sendMessage(chatId, text);
        console.log(`[Bridge] ✅ Sent message to ${digits}`);
        res.json({ success: true, phone: digits });
    } catch (err) {
        console.error('[Bridge] Send failed:', err.message);
        res.status(500).json({ error: err.message });
    }
});

app.listen(BRIDGE_PORT, () => {
    console.log(`[Bridge] Web UI running at http://localhost:${BRIDGE_PORT}`);
});

const client = new Client({
    authStrategy: new LocalAuth({ dataPath: './session' }),
    puppeteer: {
        headless: true,
        executablePath: process.env.PUPPETEER_EXECUTABLE_PATH || undefined,
        args: [
            '--no-sandbox',
            '--disable-setuid-sandbox',
            '--disable-dev-shm-usage',
            '--disable-dev-shm-usage',
            '--no-first-run',
            '--disable-gpu'
        ]
    }
});

client.on('qr', async (qr) => {
    console.log('\n[WhatsApp] QR code ready — scan with your phone:');
    qrcode.generate(qr, { small: true });
    console.log(`\nBrowser: http://localhost:${BRIDGE_PORT}\n`);
    qrCodeDataUrl = await QRCode.toDataURL(qr);
});

client.on('ready', async () => {
    isReady = true;
    clientInfo = client.info;
    qrCodeDataUrl = null;
    console.log(`[WhatsApp] ✅ Connected as: ${clientInfo.pushname} (${clientInfo.wid.user})`);
    notifySpringBoot('CONNECTED', { phone: clientInfo.wid.user, name: clientInfo.pushname });
    await syncRecentChats();
});

client.on('disconnected', (reason) => {
    isReady = false;
    console.log('[WhatsApp] ❌ Disconnected:', reason);
    notifySpringBoot('DISCONNECTED', { reason });
});

client.on('message', async (message) => {
    await handleMessage(message);
});

client.on('message_create', async (message) => {
    if (message.fromMe) return;
    await handleMessage(message);
});

function shouldSkipMessage(message) {
    if (message.isStatus) return 'status';
    const from = message.from || '';
    if (from.endsWith('@g.us')) return 'group';
    if (from === 'status@broadcast') return 'broadcast';
    return null;
}

function extractPhone(message, contact) {
    if (contact?.number) {
        return contact.number.replace(/\D/g, '');
    }
    if (contact?.id?.user) {
        return contact.id.user;
    }
    const from = message.from || '';
    return from
        .replace('@c.us', '')
        .replace('@lid', '')
        .replace('@s.whatsapp.net', '');
}

async function handleMessage(message) {
    try {
        const skip = shouldSkipMessage(message);
        if (skip) return;

        const rawId = message.id?._serialized || message.id?.id || String(Date.now());
        if (processedIds.has(rawId)) return;
        processedIds.add(rawId);

        const contact = await message.getContact();
        const body = message.body || '';

        if (!body && !message.hasMedia) return;

        const payload = {
            source: 'whatsapp',
            rawId,
            senderPhone: extractPhone(message, contact),
            senderName: contact?.pushname || contact?.name || contact?.number || message.from,
            content: body || '[media message]',
            hasMedia: message.hasMedia,
            isGroup: false,
            receivedAt: new Date((message.timestamp || Date.now() / 1000) * 1000).toISOString()
        };

        console.log(`[WhatsApp] 📩 ${payload.senderName}: "${payload.content.slice(0, 60)}..."`);

        const ok = await forwardToSpringBoot(payload);
        if (ok) messagesSynced++;
    } catch (err) {
        console.error('[WhatsApp] Message handling error:', err.message);
    }
}

async function syncRecentChats() {
    if (!isReady || syncing) return 0;
    syncing = true;
    let count = 0;
    console.log(`[Bridge] Syncing recent messages (up to ${SYNC_CHAT_LIMIT} chats, ${SYNC_MSG_LIMIT} msgs each)...`);

    try {
        const chats = await client.getChats();
        const personal = chats.filter(c => !c.isGroup).slice(0, SYNC_CHAT_LIMIT);

        for (const chat of personal) {
            try {
                const messages = await chat.fetchMessages({ limit: SYNC_MSG_LIMIT });
                for (const message of messages) {
                    if (message.fromMe) continue;
                    const before = processedIds.size;
                    await handleMessage(message);
                    if (processedIds.size > before) count++;
                }
            } catch (e) {
                console.warn(`[Bridge] Sync skip chat ${chat.name}:`, e.message);
            }
        }
        console.log(`[Bridge] ✅ Sync complete — ${count} new messages forwarded`);
    } catch (e) {
        console.error('[Bridge] Sync failed:', e.message);
    } finally {
        syncing = false;
    }
    return count;
}

async function forwardToSpringBoot(payload) {
    try {
        const res = await axios.post(
            `${SPRING_BOOT_URL}/api/webhook/whatsapp`,
            payload,
            { timeout: 30000, headers: { 'Content-Type': 'application/json' } }
        );
        console.log(`[Bridge] ✅ Forwarded — HTTP ${res.status}`);
        return true;
    } catch (err) {
        const detail = err.response?.status
            ? `HTTP ${err.response.status}: ${JSON.stringify(err.response.data)}`
            : err.message;
        console.error(`[Bridge] ❌ Spring Boot error: ${detail}`);
        retryQueue.push({ payload, retries: 0 });
        return false;
    }
}

async function notifySpringBoot(event, data) {
    try {
        await axios.post(`${SPRING_BOOT_URL}/api/webhook/whatsapp/status`, { event, ...data }, { timeout: 5000 });
    } catch (_) { /* optional */ }
}

const retryQueue = [];

setInterval(async () => {
    if (retryQueue.length === 0) return;
    const item = retryQueue[0];
    try {
        await axios.post(`${SPRING_BOOT_URL}/api/webhook/whatsapp`, item.payload, { timeout: 10000 });
        retryQueue.shift();
        messagesSynced++;
        console.log(`[Bridge] ✅ Retry OK (${retryQueue.length} left)`);
    } catch (_) {
        item.retries++;
        if (item.retries > 10) {
            console.error('[Bridge] ⚠️ Dropping after 10 retries');
            retryQueue.shift();
        }
    }
}, 15000);

function clearChromiumProfileLocks() {
    const sessionDir = path.join(process.cwd(), 'session', 'session');
    if (!fs.existsSync(sessionDir)) return;
    for (const name of ['SingletonLock', 'SingletonSocket', 'SingletonCookie']) {
        const file = path.join(sessionDir, name);
        try {
            if (fs.existsSync(file)) {
                fs.unlinkSync(file);
                console.log(`[Bridge] Removed stale lock: ${name}`);
            }
        } catch (_) { /* ignore */ }
    }
}

async function startWhatsAppClient() {
    if (initializing || isReady) return;
    initializing = true;
    startupError = null;
    clearChromiumProfileLocks();
    console.log('[Bridge] Starting WhatsApp client...');
    try {
        await client.initialize();
    } catch (err) {
        startupError = err.message || String(err);
        console.error('[Bridge] Initialize failed:', startupError);
        if (/profile appears to be in use|SingletonLock/i.test(startupError)) {
            clearChromiumProfileLocks();
        }
        setTimeout(() => {
            initializing = false;
            startWhatsAppClient();
        }, 15000);
        return;
    } finally {
        initializing = false;
    }
}

startWhatsAppClient();
