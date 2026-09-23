#!/usr/bin/env node
/**
 * WhatsApp Web changed internal modules so GroupMetadata can be undefined.
 * whatsapp-web.js getChats() then crashes on group chats with:
 *   TypeError: Cannot read properties of undefined (reading 'update')
 * Puppeteer often surfaces that as a cryptic short message ("r").
 * Guard the update() calls so personal-chat sync still works.
 */
const fs = require('fs');
const path = require('path');

const target = path.join(
    __dirname,
    'node_modules',
    'whatsapp-web.js',
    'src',
    'util',
    'Injected',
    'Utils.js'
);

if (!fs.existsSync(target)) {
    console.warn('[patch-wwebjs] Utils.js not found — skip');
    process.exit(0);
}

let src = fs.readFileSync(target, 'utf8');
const marker = '/* patched-groupMetadata-update */';
if (src.includes(marker)) {
    console.log('[patch-wwebjs] Already patched');
    process.exit(0);
}

const original = `            const groupMetadata =
                window.require('WAWebCollections').GroupMetadata ||
                window.require('WAWebCollections').WAWebGroupMetadataCollection;
            await groupMetadata.update(chatWid);`;

const patched = `            ${marker}
            const groupMetadata =
                window.require('WAWebCollections').GroupMetadata ||
                window.require('WAWebCollections').WAWebGroupMetadataCollection;
            if (groupMetadata && typeof groupMetadata.update === 'function') {
                await groupMetadata.update(chatWid);
            }`;

if (!src.includes(original)) {
    console.warn('[patch-wwebjs] Expected GroupMetadata block not found — library may have changed');
    process.exit(0);
}

src = src.replace(original, patched);
fs.writeFileSync(target, src);
console.log('[patch-wwebjs] Patched getChatModel GroupMetadata.update guard');
