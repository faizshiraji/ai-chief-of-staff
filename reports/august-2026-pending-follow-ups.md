# August 2026 Pending Follow-ups Report

**Prepared:** 1 Sep 2026 (Asia/Dhaka) · **Updated:** 1 Sep 2026 (supplement — your notes)  
**Period covered:** 1–31 Aug 2026 (items still open as of today)  
**For:** Faiz — Stardust Telecom Ltd.

> Ei report ta Action Center, team checklist, Jira, calendar, Exchange mail, ar WhatsApp — sob channel theke pull kora. Pending mane ekhono close hoyni ba apnar action dorkar. **Section 9** e apnar manually add kora items ache.

---

## 1. Channel data snapshot (as of 1 Sep 2026)

| Channel | DB total | August 2026 | Latest activity | Notes |
|---------|----------|-------------|-----------------|-------|
| **Exchange mail** | 2,393 | 350 | 1 Sep 10:32 AM | August mail mostly ingested; many summaries still `API_ERROR_400` (rate limit during batch — re-analyze later) |
| **WhatsApp** | 4,173 | 873 | 31 Aug 12:06 PM | Bridge connected; latest from Faisal (Mime Health UAT) |
| **Calendar** | 326 events | — | Through Dec 2026 | August meetings synced; **agenda/minutes empty** on all August meetings checked |
| **Jira** | **860 open** | — | Synced 31 Aug | 597+ issues touched in last sync cycle |
| **Team checklist** | **4 OPEN** | 4 created 30 Aug | All overdue reminders | 2 DONE (completed earlier) |

**Roster configured:** 19 My team · 1 Cross-team (Hasib)

---

## 2. Section A — My team theke pending (manual checklist)

Action Center → **Open follow-ups** → filter **My team**. Ekhono **4 ta OPEN** — sob **GET_UPDATE**, remind date **30 Aug** (overdue).

| # | Person | Role | Action | What to follow up | Remind | Status |
|---|--------|------|--------|-------------------|--------|--------|
| 1 | **Md Sohel** | Sr. AGM | Get update | **KTBL O&M BRS Finalize** — Mustakim BRS share koreche; Sohel theke OK pele KTBL ke pathano | 30 Aug 12:00 | ⚠️ Overdue |
| 2 | **Md Sohel** | Sr. AGM | Get update | **Assurance Report** — approval pele respective company te pathano | 30 Aug 12:00 | ⚠️ Overdue |
| 3 | **Stein Joachim Rebeiro** | Asst. Engineer | Get update | **CCL & CCDL Access Control (RBAC)** — full module list chao | 30 Aug 15:00 | ⚠️ Overdue |
| 4 | **Md Mostafijur Rahman** | Engineer | Get update | **CCDL MRR Issues** — client side issue; 25 Aug night release expect chilo; tested & confirmed update lagbe | 30 Aug 15:00 | ⚠️ Overdue |

**Calendar reminders linked (same items):** events #325, #326, #327, #328 — sob overdue, agenda/minutes nai.

### Completed in August (reference)

| Person | Item | Closed |
|--------|------|--------|
| — | 2 items marked **DONE** in checklist | Before 30 Aug |

---

## 3. Section B — My team Jira follow-ups (auto)

Jira theke team roster er upor base kore. **Stale** = 3+ din update nai ([`staleDays=3`](backend/src/main/java/com/stardust/assistant/connector/jira/JiraSettings.java)).

### Open load by assignee (roster members)

| Assignee | Open | Overdue due-date | Stale (3d+) |
|----------|------|------------------|-------------|
| Md Zahid Hassan | 123 | 0 | 113 |
| Mamun Reza | 116 | 0 | 3 |
| Saif Ahmed Anik | 115 | 0 | 106 |
| A K M Faisal | 67 | 0 | 4 |
| Stein Joachim Rebeiro | 58 | **4** | 7 |
| Mustakim Rahman | 45 | 0 | 14 |
| Md Sohanur Rahman | 40 | 0 | 7 |
| Sharif Rayhan Ahmed | 34 | 0 | 9 |
| ABM Shihab Uddin | 18 | 0 | 11 |
| Md Mostafijur Rahman | 3 | 0 | 0 |
| Monir Hossen | 3 | 0 | 3 |

### Priority callouts — August e move hoyeche / meeting e discuss korar moto

| Key | Summary | Assignee | Status | Last update |
|-----|---------|----------|--------|-------------|
| **DO-5531** | Associate Portal: Expiry summary report wrong reseller ID | Monir Hossen | To Do | 25 Aug |
| **DO-5530** | Associate Portal: Wallet history modal shows previous user | Monir Hossen | To Do | 25 Aug |
| **CCL-3406** | Stock balance mismatch (Inv Move / Material Ledger / Item Register) | Md Sohanur Rahman | Issue Found | **31 Aug** |
| **CCL-3418** | Material ledger — raw + finish + gift items | A K M Faisal | QA Testing | 25 Aug |
| **CCL-3449** | Category Wise Inventory Summary — child category filter | Md Sohanur Rahman | To Do | **31 Aug** |
| **CCL-3420** | Inventory Balance — finish goods in report | Md Sohanur Rahman | To Do | **31 Aug** |
| **CCL-3345** | Advice form — labor office & retailer behavior | Md Mostafijur Rahman | Issue Found | **31 Aug** |
| **CCL-3090** | Order Exchange — allocation number & loading slip | Md Mostafijur Rahman | Issue Found | **31 Aug** |
| **DO-5355** | FTTX: ONU real-time power/status in client profile | ABM Shihab Uddin | Testing | 29 Aug |
| **DO-5243** | Ticket Dashboard graph rearrange | ABM Shihab Uddin | QA Testing | **31 Aug** |

### Overdue due-date tickets (team-related)

| Key | Assignee | Due | Summary |
|-----|----------|-----|---------|
| CCL-3223 | Stein Joachim Rebeiro | 18 Jun 2026 | Access Error — executive role on records |
| KTBL-15 | Stein Joachim Rebeiro | 10 Aug 2026 | VHD Portal — manual test findings v_01 |
| KTBL-16 | Stein Joachim Rebeiro | 10 Aug 2026 | VHD Portal — bill edit from PO |
| KTBL-3 | Stein Joachim Rebeiro | 23 Jul 2026 | Purchase Bill amount showing 0 |

### Meeting commitments — last team review (27 Aug) — **missing from first draft**

Weekly Team Review (27 Aug) theke ekhono open:

| Owner | Commitment | Partner | Apnar follow-up |
|-------|------------|---------|-----------------|
| **Mahbub Alum** | **Jira Sprint features enable** kora ar **current sprint** theke follow kora | **A K M Faisal** er sathe | Confirm Sprint board active, sprint name/dates, team using it weekly |
| — | Jira notification: **CCL-3448 Aug 1st Week Sprint** (1 Sep) | Faisal on sprint | Verify sprint hygiene in next leads sync |

---

### Meeting-e team ke ki ask korben (short)

- **Mahbub + Faisal** — Jira Sprint enabled? Current sprint follow korchen? Aug 1st week sprint status?
- **Monir** — DO-5530/5531 Highest: root cause + ETA this week?
- **Faisal + Sohanur** — CCL-3406/3418/3449 batch: QA sign-off & prod readiness?
- **Mostafijur** — CCL-3345/3090 + **MRR issue** (checklist #4): client-side confirm?
- **Shihab** — DO-5355 FTTX testing close when?
- **Stein** — RBAC list (checklist) + KTBL-15/16 overdue plan?
- **Saif / Zahid** — stale backlog (100+ tickets): top 3 August priorities only?

---

## 4. Section C — Cross-team / onno colleagues

### Cross-team checklist (`CROSS_TEAM`)

**0 OPEN items.** Roster e **Md. Hasibul Islam** (Sr. Asst. Manager) ache — kintu kono open follow-up add kora hoyni.

### Cross-functional threads — August theke ekhono follow-up lagbe

#### Hasib (Cross-team + email/WA)

| Source | Date | Thread | Apnar action |
|--------|------|--------|--------------|
| Email | 31 Aug | RE: **CR implementation in MiME Connect** | Scope/priority align with dev leads |
| WhatsApp | 31 Aug | **Cluster 3 Sep live** — Sohel bhai bolche; Hasib stressed, sob pending | Confirm go-live readiness with Mahbub/Sohel; realistic date |
| WhatsApp | 31 Aug | Sohaner kache info thakte pare — ask korben? | Loop Sohan if needed |
| **Your note** | — | **CGIT procurement system development** — Mr. Sohel suggested apni **immediately** Hasib ke follow-up korben; **Mr. Taki, Mr. Sohan, Md. Ataur Rahman** o ei project e involved | Ping Hasib: procurement module timeline, blockers, who owns delivery; align with Sohel's urgency |
| Email (ref) | Jun 2026 | CG IT Procurement Meeting / Procurement Module Discussion threads | Historical context — confirm if same initiative or new scope |

#### Mahbub (team roster + WA)

| Source | Date | Thread | Apnar action |
|--------|------|--------|--------------|
| Email | 30 Aug | Software Access Permission | Confirm access granted |
| Email | 26 Aug | **10.204.149.48/30 connectivity** urgent | Close loop if resolved |
| WhatsApp | 30–31 Aug | Milestone docs, **15 Sep** target, 2 Sep deadline awareness | Align milestone vs cluster live |
| **Team meeting** | 27 Aug | **Jira Sprint features enable** + current sprint follow (with Faisal) | See Section 3 — meeting commitments |

#### Burhan + Yousuf — **Play Store & App Store (CCL / CCDL sales app)**

Direct communication thread — **Burhan** apnake mail korechen, **Yousuf Bhuiyan** o loop e ache. CCPLC/CCDL mobile sales app publish er jonno store accounts lagbe.

| Source | Date | Subject / note | Apnar action |
|--------|------|----------------|--------------|
| Email | 31 Aug | Burhan — RE: **Play Store & App Store account** to upload sales app | Reply / delegate: who creates accounts, timeline, Mustakim/mobile owner |
| Email | 1 Sep | Yousuf — Re: same thread | Coordinate Burhan ↔ Yousuf ↔ mobile/dev; single owner for store publish |
| Email | 18–23 Aug | Earlier replies same subject (Burhan + Yousuf) | Thread still open — **not closed** |
| Email | 31 Aug | Burhan — **SO2608-0002717** incorrect unit price (direct to you) | Route to ERP owner; reply Burhan with ETA |
| Email | 31 Aug | Burhan — Request to Update Customer Code | Assign + acknowledge |
| Email | 30 Aug | Burhan — Access Control Sheet review | Link Stein RBAC checklist (#3) |
| Email | 27–30 Aug | Empty bag transfer, ERP problem solving | Track with Sohanur/Faisal |

> **Note:** Burhan er **multiple direct mails** apnar inbox e — individually track kore reply/assign korte hobe; shudhu Jira diye cover hobe na.

#### KTBL — MS Tahrina Tanjeem

| Source | Date | Subject | Apnar action |
|--------|------|---------|--------------|
| Email | 24 Aug | RE: **NineLeaps utility for Offline Leases** (thread with Sohel) | **Lease Agreement application formula** — ki formula use hocche, **NineLeaps** theke kon software — Tahrina ke clear answer dao |
| Email | 15–24 Aug | RE: KTBL Pilot Instance Delivery | Related KTBL delivery context |

#### Sharif (team + cross ERP)

| Source | Date | Subject | Apnar action |
|--------|------|---------|--------------|
| Email | 31 Aug | **KTBL BRS Vetting — Internal** | Link to Sohel BRS follow-up (#1) |
| Email | 31 Aug | Requirement Freezing **KTBL-ERP** | Attend / delegate decision |
| Email | 27–31 Aug | **CCPLC/CCDL CR prioritization** | Product committee alignment (Tausif thread) |

#### Sohel (leadership — not only checklist)

| Source | Date | Subject | Apnar action |
|--------|------|---------|--------------|
| Email | 30 Aug | BR NAGAD ACC (r4) | Finance/ops follow-up if needed |
| Checklist | 30 Aug | KTBL BRS + Assurance Report | **Primary ping today** |

#### Tausif / Product committee

| Source | Date | Subject |
|--------|------|---------|
| Email | 31 Aug | STARDUST **Product Management Committee** meeting |

---

## 5. Section D — Apnar nijer pending (Faiz)

### Overdue reminders (calendar + checklist)

- [ ] **30 Aug 12:00** — Sohel: KTBL BRS + Assurance Report (2 items)
- [ ] **30 Aug 15:00** — Stein: RBAC list
- [ ] **30 Aug 15:00** — Mostafijur: CCDL MRR confirmation
- [ ] **30 Aug 15:00** — Mostafijur: Push notification updates (calendar reminder #324 — checklist e alada item nai, verify if still needed)

### August meetings — agenda/minutes missing

August er key meetings e **agenda ar minutes kono tai fill hoyni**. Close-out lagbe:

| Date | Meeting |
|------|---------|
| 27 Aug | Weekly Team Review — Software Engineering & DevOps |
| 26 Aug | Support Ticket Review |
| 25–31 Aug | MiME Health Integration on MiME Go (recurring) |
| 27 Aug | DevOps Developers' Discussion |
| 30 Aug | Weekly Leads Sync |
| 30 Aug | Stardust Product Management |
| 20 Aug | KTBL Pilot Instance Delivery |

→ Calendar view e **agenda + minutes** add korun jader decision/action chilo.

### Leadership / recurring (August theke carry forward)

- [ ] **MiME Health on MiME Go** — recurring Thu discussion; Intelliprove API + PRD scope
- [ ] **MiME Health — Lara (Intelliprove) mail unreplied** — foreign vendor **Lara De Clerck** (`lara.declerck@intelliprove.com`):
  - 26 Aug: *MiME Health UAT — BP scan accuracy vs. manual reference*
  - 26 Aug: *Queries on Cardiac Insights Extension & Mobile Scanning Parity*
  - **Apni ekhono reply/close korenni** — vendor follow-up priority
- [ ] **Mime Health UAT** — Faisal WA 31 Aug: log updated; review UAT status
- [ ] **CCPLC/CCDL CR prioritization** — Sharif + Burhan + committee thread
- [ ] **Play Store / App Store publish** — Burhan + Yousuf thread (CCL/CCDL sales app) — see Section 4
- [ ] **CGIT procurement system** — follow Hasib per Sohel (Taki, Sohan, Ataur involved)
- [ ] **Jira Sprint enablement** — Mahbub + Faisal (team meeting commitment)
- [ ] **Cluster go-live ~3 Sep** — Hasib escalation; align with Mahbub milestone
- [ ] **Associate Portal Highest bugs** — Monir DO-5530/5531
- [ ] **Weekly support ticket list** — **S.M. Mustafizur Rahman Prince** (`sm.mustafizur@cg-bd.com`) — **proti Thursday** apnake support tickets list share korben; recurring follow-up set korun
- [ ] **Recruitment** — process ongoing; **MS Shuvra Das** (`shuvra.das@cg-bd.com`) working — DevOps shortlist (19 Aug), Intern interview (23 Aug); review/approve next steps
- [ ] **Mail AI re-analysis** — 350 Aug emails, sob `API_ERROR_400` summary; batch re-run when rate limit clear (Tasks page → sync / batch later)

### Personal decisions (curated HIGH mail — August)

| Sender | Topic | Suggested action |
|--------|-------|------------------|
| **Lara De Clerck** (Intelliprove) | MiME Health UAT + cardiac insights queries | **Reply pending** — close loop with vendor |
| **Tahrina Tanjeem** (KTBL) | Lease formula / NineLeaps software for offline leases | Technical answer + owner |
| Burhan Uddin | SO pricing error, **Play Store/App Store**, customer code, direct mails | Route + **reply each thread** |
| Yousuf Bhuiyan | Play Store/App Store (with Burhan) | Align mobile publish plan |
| Hasibul Islam | MiME Connect CR + **CGIT procurement** (Sohel urgent) | Prioritization + procurement timeline |
| Sharif Rayhan Ahmed | KTBL BRS vetting, requirement freeze | Sync with Sohel checklist |
| Saif Ahmed Anik | File download / address correction issues | Confirm MC ops fix |
| Tausif Ahmed | Product Management Committee | Attend / prep CR list |
| **S.M. Mustafizur Rahman Prince** | ERP/support threads; **weekly ticket list Thu** | Set recurring expectation |
| **Shuvra Das** | Recruitment (DevOps shortlist, interviews) | Review pipeline status |

---

## 6. Section E — Quick action checklist (ajke priority order)

Suggested ping order:

1. [ ] **Md Sohel** — KTBL O&M BRS OK? Assurance Report approve korben?
2. [ ] **Lara (Intelliprove)** — **Reply** MiME Health UAT + cardiac insights mails (26 Aug)
3. [ ] **Hasib** — **CGIT procurement** (Sohel: immediate); cluster 3 Sep; CR priority
4. [ ] **Burhan** — **Direct mails**: Play Store/App Store thread, SO pricing, customer code — reply/assign each
5. [ ] **Yousuf** — Play Store/App Store publish plan with Burhan (CCL/CCDL app)
6. [ ] **Mahbub + A K M Faisal** — **Jira Sprint features enabled?** Current sprint follow?
7. [ ] **Stein** — RBAC full module list + KTBL-15/16 overdue plan
8. [ ] **Md Mostafijur** — MRR issue tested & confirmed? CCL-3345/3090 status?
9. [ ] **Monir** — DO-5530/5531 Associate Portal Highest
10. [ ] **A K M Faisal + Md Sohanur** — CCL-3406/3418/3449 QA/prod path
11. [ ] **Tahrina (KTBL)** — Lease Agreement formula / NineLeaps software answer
12. [ ] **Prince (sm.mustafizur@cg-bd.com)** — Confirm **every Thursday** support ticket list
13. [ ] **Shuvra** — Recruitment pipeline status (DevOps roles)
14. [ ] **ABM Shihab** — DO-5355 FTTX testing close
15. [ ] **Sharif** — KTBL requirement freeze + CCPLC/CCDL CR list
16. [ ] **Self** — August meeting minutes in Calendar; Product Committee prep

---

## 7. Where to manage in Chief of Staff

| What | Where |
|------|-------|
| Manual team follow-ups | [Action Center](/action-center) → Open follow-ups |
| Add / reopen items | Action Center → Add & manage follow-ups |
| Jira team backlog | [Jira issues](/jira/issues) + Action Center → Team Jira follow-ups |
| Tasks & delegations | [Tasks](/tasks) |
| Meeting notes | [Calendar](/calendar) |
| Full channel refresh | Action Center → **Sync all channels** |

---

## 8. Summary counts

| Bucket | Count |
|--------|-------|
| Open manual follow-ups (My team) | **4** |
| Open manual follow-ups (Cross-team) | **0** |
| Open Jira (all projects) | **860** |
| August emails in DB | **350** |
| August WhatsApp in DB | **873** |
| Overdue checklist reminders | **4** |
| Additional tracked items (Section 9) | **+10** |

---

## 9. Supplement — apnar add kora follow-ups (1 Sep 2026)

Ei items first draft e chilo na; apni manually identify korechen. Action Center e add korle future report e auto ashbe.

| # | Topic | Key people | Action type | Suggested next step |
|---|-------|------------|-------------|---------------------|
| 1 | **Play Store & App Store** for CCL/CCDL sales app publish | Burhan, Yousuf | Cross-team / client | Close thread: account owner, publish ETA, reply both |
| 2 | **Jira Sprint features** + current sprint follow | Mahbub, A K M Faisal | Team meeting action | Verify Sprint board on; weekly review in leads sync |
| 3 | **Burhan direct mails** (multiple, to you personally) | Burhan Uddin | Your inbox | Triage each mail; reply or delegate with date |
| 4 | **CGIT procurement system** — push immediately | Hasib (+ Taki, Sohan, Ataur); Sohel suggested | Cross-team | Follow Hasib: scope, timeline, blockers |
| 5 | **Weekly support ticket list** — every Thursday | S.M. Mustafizur Rahman Prince (`sm.mustafizur@cg-bd.com`) | Recurring | Confirm cadence; add calendar reminder Thu AM |
| 6 | **MiME Health — Lara (Intelliprove) unreplied** | Lara De Clerck | Vendor / your reply | Reply UAT + cardiac insights mails (26 Aug) |
| 7 | **KTBL Lease Agreement formula** — NineLeaps software | MS Tahrina Tanjeem | KTBL client | Document formula + software; reply Tahrina |
| 8 | **Recruitment ongoing** | MS Shuvra Das | HR / hiring | Check DevOps shortlist + interview outcomes |

**Tip:** Cross-team e Hasib er jonno CGIT item add korun Action Center → Cross-team → Add follow-up (action: **Get update** or **Ask**).

---

*Generated from live DB snapshot on 1 Sep 2026. Supplement added same day from your notes. Re-run **Sync all channels** in Action Center before next leadership sync for freshest mail/Jira/calendar.*
