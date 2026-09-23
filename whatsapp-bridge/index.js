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
let lastSyncResult = { messagesSynced: 0, finishedAt: null, error: null };
const processedIds = new Set();
const lidPhoneCache = new Map();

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
        trackedIds: processedIds.size,
        lastSync: lastSyncResult,
        springBootUrl: SPRING_BOOT_URL
    });
});

app.get('/sync', async (req, res) => {
    if (!isReady) {
        return res.status(503).json({ error: 'WhatsApp not connected' });
    }
    if (req.query.force === '1') {
        processedIds.clear();
        console.log('[Bridge] Cleared processed ID cache — forced re-sync');
    }
    const asyncMode = req.query.async === '1' || req.query.async === 'true';
    if (syncing) {
        return res.json({
            success: true,
            alreadySyncing: true,
            syncing: true,
            trackedIds: processedIds.size
        });
    }
    if (asyncMode) {
        syncRecentChats().catch((e) => console.error('[Bridge] Async sync error:', e.message || e));
        return res.json({ success: true, started: true, syncing: true, trackedIds: processedIds.size });
    }
    const count = await syncRecentChats();
    res.json({ success: true, messagesSynced: count, trackedIds: processedIds.size });
});

/** List group chats (name + id) for support exports. */
app.get('/groups', async (req, res) => {
    if (!isReady) {
        return res.status(503).json({ error: 'WhatsApp not connected' });
    }
    try {
        const q = String(req.query.q || '').toLowerCase().trim();
        const groups = await listGroupChatRefs(500);
        const filtered = q
            ? groups.filter(g => (g.name || '').toLowerCase().includes(q))
            : groups;
        res.json({ count: filtered.length, groups: filtered });
    } catch (err) {
        console.error('[Bridge] /groups failed:', err.message);
        res.status(500).json({ error: err.message });
    }
});

/**
 * Export messages from a group by exact/partial name.
 * GET /group-messages?name=CCPLC%20ERP%20Software%20Support&limit=800
 */
app.get('/group-messages', async (req, res) => {
    if (!isReady) {
        return res.status(503).json({ error: 'WhatsApp not connected' });
    }
    const name = String(req.query.name || '').trim();
    if (!name) {
        return res.status(400).json({ error: 'name query param required' });
    }
    const limit = Math.min(Math.max(parseInt(req.query.limit || '500', 10) || 500, 1), 2000);
    try {
        const groups = await listGroupChatRefs(500);
        const needle = name.toLowerCase();
        const match = groups.find(g => (g.name || '').toLowerCase() === needle)
            || groups.find(g => (g.name || '').toLowerCase().includes(needle));
        if (!match) {
            return res.status(404).json({
                error: 'Group not found',
                hint: 'Use GET /groups?q=... to list matches',
                available: groups.filter(g => (g.name || '').toLowerCase().includes(needle.split(/\s+/)[0] || '')).slice(0, 20)
            });
        }
        console.log(`[Bridge] Exporting group "${match.name}" (${match.id}), limit=${limit}`);
        const messages = await fetchGroupMessageModels(match.id, limit);
        res.json({
            group: match,
            count: messages.length,
            messages
        });
    } catch (err) {
        console.error('[Bridge] /group-messages failed:', err.message);
        res.status(500).json({ error: err.message });
    }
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
    // Wait for WhatsApp Web store to settle before getChats / Store access
    setTimeout(() => {
        syncRecentChats().catch(e => console.warn('[Bridge] Initial sync error:', e.message));
    }, 5000);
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
    if (from === 'status@broadcast') return 'broadcast';
    if (from.endsWith('@newsletter')) return 'newsletter';
    return null;
}

function digitsOnly(value) {
    if (!value) return '';
    return String(value).replace(/\D/g, '');
}

/** Real mobile numbers are 10–13 digits; WhatsApp @lid internal IDs are usually 14+. */
function looksLikeRealPhone(digits) {
    if (!digits || digits.length < 10 || digits.length > 13) return false;
    if (digits.startsWith('880') && digits.length === 13) return true;
    if (digits.length >= 10 && digits.length <= 12 && digits[0] !== '0') return true;
    return digits.length === 10 || digits.length === 11;
}

function jidFromContact(contact, fallbackFrom) {
    if (contact?.id?._serialized) return contact.id._serialized;
    if (contact?.id?.user) {
        const server = contact.id.server || 'c.us';
        return `${contact.id.user}@${server}`;
    }
    return fallbackFrom || '';
}

async function resolveViaLidApi(jids) {
    if (typeof client.getContactLidAndPhone !== 'function') return null;
    const unique = [...new Set(jids.filter(Boolean))];
    for (const jid of unique) {
        const cached = lidPhoneCache.get(jid);
        if (cached && looksLikeRealPhone(cached)) return cached;
    }
    try {
        const results = await client.getContactLidAndPhone(unique);
        const list = Array.isArray(results) ? results : [results];
        for (const row of list) {
            if (!row) continue;
            const pn = row.pn || row.phone || '';
            const phone = digitsOnly(String(pn).replace('@c.us', '').replace('@s.whatsapp.net', ''));
            if (looksLikeRealPhone(phone)) {
                if (row.lid) lidPhoneCache.set(row.lid, phone);
                if (row.pn) lidPhoneCache.set(row.pn, phone);
                return phone;
            }
        }
    } catch (err) {
        console.warn('[Bridge] getContactLidAndPhone failed:', err.message);
    }
    return null;
}

async function resolveSenderPhone(message, contact) {
    const from = message.from || '';
    const contactNumber = digitsOnly(contact?.number);
    const contactUserId = contact?.id?.user || '';

    // contact.number is often the LID user id — only trust if it looks like a real phone
    if (looksLikeRealPhone(contactNumber) && contactNumber !== contactUserId) {
        return contactNumber;
    }

    const jids = [from, jidFromContact(contact, from)];
    if (contactUserId && !contactUserId.includes('@')) {
        jids.push(`${contactUserId}@lid`, `${contactUserId}@c.us`);
    }

    const fromApi = await resolveViaLidApi(jids);
    if (fromApi) return fromApi;

    try {
        const chat = await message.getChat();
        const chatId = chat?.id?._serialized || '';
        if (chatId.endsWith('@c.us')) {
            const phone = digitsOnly(chatId.replace('@c.us', ''));
            if (looksLikeRealPhone(phone)) return phone;
        }
    } catch (_) { /* ignore */ }

    if (typeof contact?.getFormattedNumber === 'function') {
        try {
            const formatted = await contact.getFormattedNumber();
            const phone = digitsOnly(formatted);
            if (looksLikeRealPhone(phone)) return phone;
        } catch (_) { /* ignore */ }
    }

    if (from.endsWith('@c.us')) {
        const phone = digitsOnly(from.replace('@c.us', ''));
        if (looksLikeRealPhone(phone)) return phone;
    }

    const stripped = digitsOnly(from.replace(/@.+$/, ''));
    if (looksLikeRealPhone(stripped)) return stripped;

    console.warn(
        `[Bridge] Could not resolve real phone for ${contact?.pushname || contact?.name || from}` +
        ` (internal id ${stripped || contactUserId || 'unknown'})`
    );
    return null;
}

async function handleMessage(message) {
    try {
        const skip = shouldSkipMessage(message);
        if (skip) return;

        const rawId = message.id?._serialized || message.id?.id || String(Date.now());
        if (processedIds.has(rawId)) return;

        const contact = await message.getContact();
        const body = message.body || '';

        if (!body && !message.hasMedia) return;

        let chatId = message.from || '';
        let isGroup = typeof message.isGroupMsg === 'boolean'
            ? message.isGroupMsg
            : chatId.endsWith('@g.us');
        try {
            const chat = await message.getChat();
            if (chat?.id?._serialized) chatId = chat.id._serialized;
            if (typeof chat?.isGroup === 'boolean') isGroup = chat.isGroup;
        } catch (_) { /* ignore */ }

        const senderPhone = await resolveSenderPhone(message, contact);
        const payload = {
            source: 'whatsapp',
            rawId,
            senderPhone: senderPhone || '',
            senderLid: senderPhone ? null : digitsOnly((contact?.id?.user || message.author || message.from || '').replace(/@.+$/, '')),
            senderName: contact?.pushname || contact?.name || message.notifyName || message.from,
            content: body || '[media message]',
            hasMedia: message.hasMedia,
            chatId,
            isGroup: !!isGroup,
            receivedAt: new Date((message.timestamp || Date.now() / 1000) * 1000).toISOString()
        };

        console.log(`[WhatsApp] 📩 ${payload.senderName}: "${payload.content.slice(0, 60)}..."`);

        const ok = await forwardToSpringBoot(payload);
        if (ok) {
            processedIds.add(rawId);
            messagesSynced++;
        }
    } catch (err) {
        console.error('[WhatsApp] Message handling error:', err.message);
    }
}

/** List recent personal chat IDs from Store without full getChatModel (avoids group metadata crash). */
async function listPersonalChatRefs(limit) {
    if (!client.pupPage) return [];
    return client.pupPage.evaluate((max) => {
        const Chat = window.require('WAWebCollections').Chat;
        const models = Chat.getModelsArray() || [];
        return models
            .filter((c) => {
                if (!c || !c.id) return false;
                if (c.groupMetadata) return false;
                const id = c.id._serialized || '';
                if (id.endsWith('@g.us') || id.endsWith('@newsletter')) return false;
                return id.endsWith('@c.us') || id.endsWith('@lid') || id.includes('@');
            })
            .map((c) => ({
                id: c.id._serialized,
                name: c.formattedTitle || c.name || c.id.user || '',
                timestamp: c.t || c.timestamp || 0
            }))
            .sort((a, b) => (b.timestamp || 0) - (a.timestamp || 0))
            .slice(0, max);
    }, limit);
}

/** List group chats from Store (skip getChatModel). */
async function listGroupChatRefs(limit) {
    if (!client.pupPage) return [];
    return client.pupPage.evaluate((max) => {
        const Chat = window.require('WAWebCollections').Chat;
        const models = Chat.getModelsArray() || [];
        return models
            .filter((c) => {
                if (!c || !c.id) return false;
                const id = c.id._serialized || '';
                return !!c.groupMetadata || id.endsWith('@g.us');
            })
            .map((c) => ({
                id: c.id._serialized,
                name: c.formattedTitle || c.name || c.id.user || '',
                timestamp: c.t || c.timestamp || 0,
                participantCount: c.groupMetadata?.participants?.length
                    || c.groupMetadata?.participants?._models?.length
                    || null
            }))
            .sort((a, b) => (b.timestamp || 0) - (a.timestamp || 0))
            .slice(0, max);
    }, limit);
}

/**
 * Fetch group messages (includes fromMe) for ticket analysis export.
 * Returns plain JSON-friendly models (not Message class instances).
 */
async function fetchGroupMessageModels(chatId, limit) {
    if (!client.pupPage) return [];
    return client.pupPage.evaluate(async (id, max) => {
        const msgFilter = (m) => {
            if (!m || m.isNotification) return false;
            return true;
        };

        const chat = await window.WWebJS.getChat(id, { getAsModel: false });
        if (!chat || !chat.msgs) return [];

        let msgs = chat.msgs.getModelsArray().filter(msgFilter);
        while (msgs.length < max) {
            const loadedMessages = await window
                .require('WAWebChatLoadMessages')
                .loadEarlierMsgs({ chat });
            if (!loadedMessages || !loadedMessages.length) break;
            msgs = [...loadedMessages.filter(msgFilter), ...msgs];
        }

        if (msgs.length > max) {
            msgs.sort((a, b) => (a.t > b.t ? 1 : -1));
            msgs = msgs.splice(msgs.length - max);
        }

        return msgs.map((m) => {
            const model = window.WWebJS.getMessageModel(m);
            const author =
                m.author?._serialized
                || m.author
                || (m.id?.participant)
                || '';
            let authorName = m.notifyName || '';
            try {
                const contact = m.senderObj || m.authorObj;
                if (contact) {
                    authorName = contact.pushname || contact.name || contact.verifiedName || authorName;
                }
            } catch (_) { /* ignore */ }
            return {
                id: model.id?._serialized || model.id || null,
                body: model.body || '',
                type: model.type || 'chat',
                timestamp: model.timestamp || m.t || null,
                fromMe: !!(model.id?.fromMe || m.id?.fromMe),
                author,
                authorName,
                hasMedia: !!(model.hasMedia || (model.type && model.type !== 'chat' && model.type !== 'revoked')),
                ack: model.ack
            };
        });
    }, chatId, limit);
}

/**
 * Fetch inbound messages for a chat without Chat.getChatModel / getChatById
 * (those crash on some LID contacts after WhatsApp Web module changes).
 */
async function fetchInboundMessageModels(chatId, limit) {
    if (!client.pupPage) return [];
    return client.pupPage.evaluate(async (id, max) => {
        const msgFilter = (m) => {
            if (!m || m.isNotification) return false;
            if (m.id?.fromMe) return false;
            return true;
        };

        const chat = await window.WWebJS.getChat(id, { getAsModel: false });
        if (!chat || !chat.msgs) return [];

        let msgs = chat.msgs.getModelsArray().filter(msgFilter);
        while (msgs.length < max) {
            const loadedMessages = await window
                .require('WAWebChatLoadMessages')
                .loadEarlierMsgs({ chat });
            if (!loadedMessages || !loadedMessages.length) break;
            msgs = [...loadedMessages.filter(msgFilter), ...msgs];
        }

        if (msgs.length > max) {
            msgs.sort((a, b) => (a.t > b.t ? 1 : -1));
            msgs = msgs.splice(msgs.length - max);
        }

        return msgs.map((m) => window.WWebJS.getMessageModel(m));
    }, chatId, limit);
}

async function syncRecentChats() {
    if (!isReady || syncing) return 0;
    syncing = true;
    let count = 0;
    console.log(`[Bridge] Syncing recent messages (up to ${SYNC_CHAT_LIMIT} chats, ${SYNC_MSG_LIMIT} msgs each)...`);

    try {
        let refs = [];
        try {
            const personal = await listPersonalChatRefs(SYNC_CHAT_LIMIT);
            let groups = [];
            try {
                groups = await listGroupChatRefs(Math.min(20, SYNC_CHAT_LIMIT));
            } catch (ge) {
                console.warn('[Bridge] Store group list failed:', ge.message);
            }
            refs = [...personal.map((r) => ({ ...r, isGroup: false })),
                    ...groups.map((r) => ({ ...r, isGroup: true }))]
                .sort((a, b) => (b.timestamp || 0) - (a.timestamp || 0))
                .slice(0, SYNC_CHAT_LIMIT);
            console.log(`[Bridge] Listed ${personal.length} personal + ${groups.length} group chat(s) via Store`);
        } catch (e) {
            console.warn('[Bridge] Store chat list failed, falling back to getChats:', e.message);
            const chats = await client.getChats();
            refs = chats
                .sort((a, b) => (b.timestamp || 0) - (a.timestamp || 0))
                .slice(0, SYNC_CHAT_LIMIT)
                .map((c) => ({
                    id: c.id._serialized,
                    name: c.name || '',
                    timestamp: c.timestamp || 0,
                    isGroup: !!c.isGroup
                }));
        }

        const Message = require('whatsapp-web.js/src/structures/Message');
        console.log(`[Bridge] Syncing ${refs.length} chat(s)...`);

        for (const ref of refs) {
            try {
                const models = ref.isGroup
                    ? await fetchGroupMessageModels(ref.id, SYNC_MSG_LIMIT)
                    : await fetchInboundMessageModels(ref.id, SYNC_MSG_LIMIT);
                for (const data of models) {
                    const message = new Message(client, data);
                    const before = processedIds.size;
                    await handleMessage(message);
                    if (processedIds.size > before) count++;
                }
            } catch (e) {
                console.warn(`[Bridge] Sync skip chat ${ref.name || ref.id}:`, e.message);
            }
        }
        console.log(`[Bridge] ✅ Sync complete — ${count} new forwarded (${processedIds.size} ids tracked)`);
        lastSyncResult = { messagesSynced: count, finishedAt: new Date().toISOString(), error: null };
    } catch (e) {
        console.error('[Bridge] Sync failed:', e.message || e);
        if (e.stack) console.error(e.stack);
        lastSyncResult = {
            messagesSynced: count,
            finishedAt: new Date().toISOString(),
            error: e.message || String(e)
        };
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
        const tag = res.data?.stored ? 'stored' : (res.data?.duplicate ? 'duplicate' : 'ok');
        console.log(`[Bridge] ✅ Forwarded (${tag}) — HTTP ${res.status}`);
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
    const batch = retryQueue.splice(0, 10);
    for (const item of batch) {
        try {
            await axios.post(`${SPRING_BOOT_URL}/api/webhook/whatsapp`, item.payload, { timeout: 10000 });
            if (item.payload?.rawId) processedIds.add(item.payload.rawId);
            messagesSynced++;
            console.log(`[Bridge] ✅ Retry OK (${retryQueue.length} left)`);
        } catch (_) {
            item.retries++;
            if (item.retries > 10) {
                console.error('[Bridge] ⚠️ Dropping after 10 retries');
            } else {
                retryQueue.push(item);
            }
        }
    }
}, 3000);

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

// Linked-device Web clients often miss live pushes — poll recent chats every 60s
setInterval(() => {
    if (isReady && !syncing) {
        syncRecentChats().catch(e => console.warn('[Bridge] Periodic sync error:', e.message));
    }
}, 60000);

startWhatsAppClient();
