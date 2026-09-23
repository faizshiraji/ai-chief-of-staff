# Weekly Leads Sync — Meeting Minutes

**Date:** Sunday, 20 September 2026  
**Meeting:** Team Leads Sync — releases, UAT process, multi-product plan  
**Context:** Release day for **CCL v2.3** (also still carrying slipped **v2.2**). Outcome: *“we have successfully failed for release.”*  
**Jira addendum:** Live board refresh **21 Sep 2026** from digicontc.atlassian.net (`CCL`, `DO`, `KTBL`, `CCDL`).

**Participants (from discussion):** Leads including discussion with **Mustakim**, **Sharif**, **Sohan**, **Abdullah**, **Mahbub**, **Boran** (client coordinator, referenced), **Hasib**, **Prince**, **Ataur**, **Stein**, and others joining mid-meeting on Dugdugi / MiME Health / CG HRIS tracks.

---

## 1. Executive summary

| Topic | Outcome |
|-------|---------|
| **CCL v2.2 + v2.3** | **Neither shipped** on 20 Sep. v2.3 work largely complete; **v2.2 MRR Cancel** still not complete — shared branching blocks shipping them separately |
| **Root cause (agreed)** | Git branching not planned for independent version cuts; child/subtask dependencies keep both trains coupled |
| **Ship rule (reaffirmed)** | Do **not** take known bugs into release — full complete preferred over “one week of bugs → one month of fallout” |
| **UAT / stakeholder sign-off** | **Adopt short UAT path:** deliver to **pilot**, get coordinator (**Boran**) confirm; delay on confirm = **client issue**, not vendor delay. Avoid multi-department chase that kills timeline |
| **Next planning sit** | **Mon 21 Sep morning** — BE + QA (+ Sohan/Abdullah) deep-dive on **MRR**; also review **v2.4** pull-forward candidates |
| **New sprint declare** | **Thu 24 Sep** — after v2.2/v2.3 close-out push; load-balance so free capacity (e.g. Shift Lead) can pull from v2.4 |
| **Dugdugi** | Work-2 train finished early (**~10/13 Sep** vs target **24 Sep**). Declare **Work-3 on 24 Sep**. Admin MRC tasks expected complete today → then declare that release |
| **MiME Health / MiME Go** | Backend + payment path first while UI designer iterates; **MiME Go user-wise notifications** = separate release |
| **IT Procurement + FEMIS → CG HRIS** | Close as **QA + deployment** under CG HRIS epic; **Prince** owns full-cycle closure with Hasib / Taki / Delowar |
| **KTBL** | Requirement/BRS lock by **~24 Sep**, SRS path toward **30 Sep**; client signs **BRS** (not tech SRS). Clarify Sohel vs client direction |

---

## 2. CCL / CCDL — release failure (v2.2 & v2.3)

### 2.1 What happened
- **Today (20 Sep)** was the release date. Team closed with: release **not shipped**.
- **v2.3** is largely complete (ahead of original sequencing).
- **v2.2** (MRR Cancel / CR path) is **not** complete — started as a small task, then spawned many **subsidiary dependencies** and QA subtasks; timeline broke.
- Last engineering call: **no shipping with open bugs** — finishing the MRR path fully preferred over releasing with known defects.

### 2.2 Why v2.2 and v2.3 could not ship independently
Agreed correction in-room:
1. Both versions **should** have been shippable separately.
2. They were not, because **branching was not designed with version independence in mind**.
3. Related child/subtask dependencies remain across versions — cutting one still leaves the other entangled.

**Forward practice:** plan branch capacity so that if a feature must be dropped, the rest of a version can still advance.

### 2.3 Live Jira snapshot (21 Sep) — aligns with discussion

#### CCL Release **v2.2** (start 7 Sep · due **13 Sep** · still **unreleased**) — 19 issues
| Status | Count | Notes |
|--------|------:|-------|
| Ready For Deployment | 16 | Bulk of board is deploy-ready |
| In Progress | 1 | **CCL-3413** MRR cancel / Vendor Return Adjustment — **Sohan** |
| To Do | 1 | **CCL-3493** Purchase Bill / QC-rejected MRR billable qty — **Sohan** |
| Won't Do | 1 | CCL-3484 |

**Blocker still on the board:** MRR cancel path (**CCL-3413**) not Ready — matches “v2.2 incomplete → blocks clean cut.”

#### CCL Release **v2.3** (start 13 Sep · due **20 Sep** · still **unreleased**) — 16 issues
| Status | Count | Notes |
|--------|------:|-------|
| Ready For Deployment | 9 | Weight Scale set, Road Plan, Sales Notification, etc. |
| Done | 5 | SPC/PCC, Other Weight, Money Receipt reports |
| QA Testing | 2 | **CCL-3495** Vehicle forwarding; **CCL-3490** merge constraint |

Matches discussion: **v2.3 largely ready**, held because coupled train / process call.

#### CCL Release **v2.4** (start 20 Sep · due **27 Sep**) — 9 issues
| Key | Status | Owner | Relevance to MoM |
|-----|--------|-------|-------------------|
| CCL-3427 | QA Testing | Stein | New PO / LC format (C process) — already in QA; discussed as pull-forward candidate |
| CCL-3423 | DECISION PENDING | Sharif | **Tolerance quantity receiving** — SCM meeting **Mon 21 Sep 3:00** with Boran |
| CCL-3441 / 3444 | DECISION PENDING | Sharif | Sales exec / supervisor UI — pending ~2 weeks |
| CCL-3486 / 3487 | Issue Found | Sohan / Sharif | MRR / tolerance fallout moved onto v2.4 |
| CCL-3443 | To Do | Shibly | Combo pack gift |
| CCL-3439 | To Do | Sohan | Delivery Register packing filter |

#### CCL Release **v2.5** (due 4 Oct) — 2 To Do items (Wing-Zone-District, Fleet report roles)

### 2.4 Decisions — CCL
| Decision | Detail |
|----------|--------|
| Do not force-ship half-done MRR | Confirmed |
| Treat branching as a first-class release capacity | For next trains — isolate droppable features |
| **Mon 21 Sep AM** | BE + QA sit: MRR in detail (locking / remaining mystery tasks); also **v2.4** task pick |
| **Thu 24 Sep** | Declare new sprint after current close-out |
| Capacity pull-forward | If Shift Lead (or others) free of v2.2/v2.3, pull ready **v2.4** items so next release shows **feature-wise** progress (not empty version labels) |
| Sohan focus | Keep Sohan on MRR-critical path; redistribute other v2.4 work |

**Opened side note (start of call):** CCL vs CCDL **prefix** on screens — still unclear which screen shows CCL where CDL/CCDL expected; mail follow-up was promised but not received. (Redis / config referenced.) Track separately from release cut.

---

## 3. UAT / pilot / stakeholder sign-off (process)

### 3.1 Problem stated
- Ideal: tester UAT with business → deliver → **main stakeholder sign-up** before production.
- Reality: chasing **multiple departments** via Boran burns weeks; people unavailable; data requests (“give me live data / build scenarios”) multiply delay (**2–3 weeks minimum** per release risked).
- Client historically often **does not test** on pilot for months, then objects after live.

### 3.2 Agreed operating model (short process)
1. Vendor responsibility = **fulfill committed requirements** on the committed timeline — **not** run the client’s internal operations.
2. Deliver to **pilot** on committed date; walkthrough / explain once.
3. **Boran** (coordinator) gathers requirement and owns **confirm** — departments do not hold release liability indefinitely.
4. Give a **reasonable confirm window** (discussion floated ~7 days as example, not a fixed SLA) — if no confirm, treat as client delay; deploy when feedback arrives **or** on explicit “go live blind” instruction.
5. Pilot = **developer done** (unless bugs/CRs return). Production cut is infra / DevOps concern after confirm.
6. New observations after seeing the feature → **new CR / next year backlog**, not reopen closed scope endlessly.
7. Keep FRS / stories / acceptance criteria as the contract — post-hoc “it should have been here” challenged against signed scope.

**Explicit agreement:** If client delays confirm, **that is not our schedule miss**. We stay ready to deploy on their feedback day.

### 3.3 Caution retained
- Showing features early can spawn more CRs (experience from EMS-era UAT → observation churn). Short process accepted as correct; still need discipline so emotional “polish forever” does not return.

---

## 4. Dugdugi

| Item | Status / plan |
|------|----------------|
| Admin MRC / admin page features | ~4 tasks with vendor (Prince track); **1 done, 3 pending** — expected **complete today (20 Sep)** → then **declare that release** |
| Payment | Called out: **no payment in last ~3 months** (commercial follow-up, not engineering blocker for declare) |
| Work-2 (aka “web/work 2”) | Target was **24 Sep**; **completed ~10–13 Sep** — ahead |
| Work-3 | **Declare on Thu 24 Sep**; no other critical items this week before that |
| Ownership | Upcoming Dugdugi releases = **full internal ownership**; deepen codebase understanding (not blind vendor handoff) |
| Mobile / Jira | Mobile app work **not well managed in Jira** — add stories; after internal add, assign outward vendor tasks explicitly |
| Vendor handoff | Vendor gives a **single completion date** in Dugdugi group; **Hasib** confirms pilot after merge; team must **understand what changed** (admin config + backend data shapes for analytics — may need attribute/column redesign beyond vendor’s single-column shortcuts) |
| Parallel live risk | Vendor already pushes to live; **hold our overlapping features off live** until merge/test understanding is clear (Mahbub guidance). Prefer short parallel window, not long dual-ownership chaos |
| Scope control | Vendor scoped down to **this version only**; admin entry only when backend-linked (reward / sticker / ads). **Web-3 date referenced as ~5 Oct** in discussion |

**Prep before 23–24 Sep:** internal exercise — understand Work-3/4 features, dependent scripts, UI gaps that need design support — risk early so main timeline is not hit.

---

## 5. MiME Health / MiME Go

| Item | Decision |
|------|----------|
| UI vs backend | Designer continues UI; **backend + payment integrations proceed in parallel** |
| MiME Go notifications | **User-wise notifications** to be properly activated — **separate release** |
| Test users / bad OTP data | Test data stays on test; **no production migration of junk users**. Live = reset / separate environment. Super-admin delete would also need IntelliProve delete if ever required — not urgent |
| IntelliProve keys | Test keys now; production keys later → users recreate — expected |

---

## 6. IT Procurement + FEMIS → CG HRIS

| Item | Detail |
|------|--------|
| Direction | Retire **FEMIS** (3rd-party inventory, ~1 year license left) and old task-management path; **CG HRIS** module already built + **data migration done**; Hasib tested/confirmed |
| Our work | **Re-check (tech) → confirm → go** — Hasib is non-dev; we own QA + deployment |
| Process change | Small process deltas exist — need business walkthrough, not only “as-is screen match” |
| Jira hygiene | **No new Confluence/Jira space** — use existing **CG HRIS**; create **Epic** (IT Procurement & FEMIS) + stories from session outcomes |
| Billing | Treated as **internal** for now; release still handled as normal work |
| Ownership | **Prince** full responsibility to close: take handoff from **Hasib**, use FEMIS knowledge, align full cycle with **Taki** + **Delowar**; session **Mon 21 Sep** → outcomes become epic/stories → CG HRIS release version |

Also: close **IT Procurement** confirmation via **Stein** this week if still open.

---

## 7. KTBL / KDBL track

| Item | Detail |
|------|--------|
| Pain | Conflicting direction — client vs **Sohel** (e.g. auto PO / MRR style asks); business not clear; pressure for **SRS signed by 30 Sep** with few working days |
| Clarified path | Lock **requirements / BRS by ~24 Sep** → then SRS internally toward **30 Sep** |
| Client sign | Client signs **BRS** (business). **SRS is internal** — avoid dragging client into tech stack debates |
| Open Jira (21 Sep) | **KTBL-3** Purchase Bill amount=0 (Stein, QA — long-running); **KTBL-4** Accounting pilot prep (Mustakim, QA); KTBL-18 Collection column; KTBL-1/14/2 docs & vendor portal / dashboard |

---

## 8. MiME Connect (DO) — Jira side note (not deep in transcript)

**MC Release v6.18** still **no `releaseDate`** in Jira. Live board (21 Sep): **13 Ready for Deployment**, **6 Done**, **1 Testing** (DO-5546). Large Ready pile (Shihab OLT/NAS/FTTX set) is waiting on a declared cut — same hygiene gap as prior weeks.

---

## 9. Action items

| # | Action | Owner | Due |
|---|--------|-------|-----|
| 1 | Finish **MRR Cancel** path (**CCL-3413** + remaining MRR To Dos); hand Ready | Sohan (+ Stein/Faisal QA) | ASAP — blocks v2.2 |
| 2 | **Mon AM** sit: BE + QA (+ Sohan/Abdullah) — MRR detail, locking, remaining mystery tasks | CCL leads | **21 Sep AM** |
| 3 | SCM / Boran meeting on **Tolerance** (**CCL-3423**) | Sharif / Boran | **21 Sep 15:00** |
| 4 | Decide v2.4 pull-forward for free capacity (e.g. PO format **CCL-3427**, Shift Lead items) | Sharif + Faisal + Mahbub | **21 Sep** |
| 5 | **Declare new sprint** after close-out | Leads | **Thu 24 Sep** |
| 6 | Enforce **branch isolation** so versions can ship independently | Mahbub + CCL leads | Next trains |
| 7 | Run **short UAT/pilot confirm** model with Boran (window + confirm = go) | Sharif / Faisal / Boran | Ongoing |
| 8 | Dugdugi: complete admin MRC tasks → **declare release**; prep Work-3 declare | Faisal / Hasib / Prince | **20–24 Sep** |
| 9 | Dugdugi: Jira stories for mobile + vendor-assigned tasks; post-merge understanding with Hasib | Faisal / Mahbub | This week |
| 10 | Hold overlapping **our** Dugdugi features off live until merge understanding clear | Mahbub | Until cleared |
| 11 | MiME Health: backend/payment advance; MiME Go notifications as **separate release** | Faisal / Health | Parallel |
| 12 | **Prince** owns IT Procurement + FEMIS closure with Hasib; session → CG HRIS epic/stories | Prince | **21 Sep session** → then close |
| 13 | Stein: confirm/close **IT Procurement** testing loop this week | Stein | This week |
| 14 | KTBL: BRS/requirement lock ~**24 Sep**; SRS internal → **30 Sep**; escalate Sohel vs client conflict | Mustakim / Sharif / Faiz | **24–30 Sep** |
| 15 | **MC v6.18:** set `releaseDate` and cut Ready pile (13 items Ready) | Mahbub | This week |
| 16 | Clarify **CCL vs CCDL prefix** screen question (mail follow-up) | Mustakim / config owner | Follow-up |

---

## 10. Upcoming week calendar (as left in meeting + Jira)

| When | What |
|------|------|
| **Mon 21 Sep AM** | MRR deep-dive (BE+QA); v2.4 capacity pick |
| **Mon 21 Sep 15:00** | Tolerance / SCM with Boran |
| **Mon 21 Sep** | Prince–Hasib IT Procurement / FEMIS session |
| **Thu 24 Sep** | Declare **new CCL sprint**; declare **Dugdugi Work-3**; KTBL requirement lock target |
| **~27 Sep** | CCL **v2.4** due (Jira) |
| **~30 Sep** | KTBL SRS pressure date (internal after BRS) |
| **~5 Oct** | Dugdugi Web-3 date referenced in discussion |
| **4 Oct** | CCL **v2.5** due (Jira) |

---

## 11. One-line close

**v2.2 (MRR) + shared branching blocked a clean 20 Sep cut even though v2.3 was largely ready.** Team keeps the “no known bugs in release” bar, adopts a **short pilot-confirm UAT** model, sits **Monday** on MRR/v2.4, declares the next sprint and Dugdugi Work-3 on **Thursday 24 Sep**, and closes IT Procurement/FEMIS under CG HRIS with Prince owning the cycle.

---

*Sources: meeting transcript (Bangla/English); live Jira pull 21 Sep 2026; prior leads MoM `team-leads-sync-2026-09-13.md` / Thursday review `team-sync-2026-09-17.md`.*
