# Weekly Leads Sync — Meeting Minutes

**Date:** Sunday, 13 September 2026  
**Time:** ~3:30 PM  
**Meeting:** Weekly Leads Sync — Software Engineering & DevOps  
**Chair:** Faiz Shiraji (Doller)  
**Context:** Close-out of CCL Release **v2.2** (was due today) and plan for **v2.3 / 20 Sep**; also **MiME Connect (DO)**, Dugdugi, MiME Health, CG HRIS.  
**Jira addendum:** MiME Connect release board refreshed **14 Sep 2026** from digicontc.atlassian.net (`DO`).

**Participants (from discussion):** Faiz Shiraji, A.K.M. Faisal, Sharif Rayhan Ahmed, Mahbub Alum Talukder, and others joining mid-meeting. **Sohan** was not present at start (called/messaged); attendance discipline for Sunday/Thursday syncs was reinforced.

---

## 1. Executive summary

| Topic | Outcome |
|-------|---------|
| **CCL Release v2.2 (today 13 Sep)** | **Deferred** — cannot ship with Issue Found on **MRR cancel / related**; same-branch risk of half-done work |
| **v2.2 new target** | **Wednesday 16 Sep** — ship full v2.2 board (including MRR) **only if** QA can finish by **15 Sep**; else slip again |
| **CCL Release v2.3** | Remains **Sunday 20 Sep**; Dev must hand off by **~16 Sep**; QA owns **17–19 Sep** |
| **Branching** | From **next releases**: ready features on isolatable branches; no half-done work in production deploy |
| **Release rhythm (rule)** | Dev complete **2 days before** release date; release day = infra + final only — **no coding** |
| **Dugdugi / MiME Health / CG HRIS** | Faisal to clean this week’s release lists; Health Wave-2 backend push toward **26 Sep**; CG HRIS Oct 1 track |
| **MiME Connect (DO)** | **v6.17.1 Released 12 Sep**; current train **v6.18** = **4/13 (30.8%)**, **no weekly releaseDate** — set date + tag unversioned Ready items this week |

---

## 2. CCL Release v2.2 — what happened today

### 2.1 Scope status
- Prior weekly board had **~10 tasks**; discussion: **~9 could go**, **1 (MRR-related) held**.
- **MRR cancel / Vendor return** (and linked inventory/report impacts) still has **Issue Found** after QA.
- Flow required: Sohan fixes → Faisal retests → then Ready for Deployment. **Sohan’s fix not finished** at meeting time (NID/other testing also in flight).
- Other items (reports etc.) were largely toward Ready for Deployment; **MRR was the emergency / blocker**.

### 2.2 Why deploy did not proceed today
1. **Issue Found** on MRR — cannot release knowingly broken / incomplete path.  
2. **Same branch** for all v2.2 work — dropping MRR still needs **re-test of remaining commits** (Mahbub): deploy plan cannot be finalized until the “without MRR” build is verified.  
3. Team had already agreed (post prior deploy pain): **only tested Ready items** should go; **Thursday** had flagged “what won’t go” — but branching was **not executed**, so today’s choice became all-or-wait.

### 2.3 Decisions — v2.2
| Decision | Detail |
|----------|--------|
| **Do not deploy v2.2 on 13 Sep** | Confirmed in-room |
| **Target v2.2 → Wed 16 Sep** | Prefer ship **complete v2.2** (MRR included), not a stripped set, unless branch isolation exists |
| **Hard gate** | If MRR (and agreed v2.2 set) is **not with QA by 15 Sep lunch / end-of-day as agreed**, **do not force 16 Sep** — defer rather than half-ship |
| **Overtime allowed** | Team to finish v2.2 with overtime if needed — client-facing commitment already slipped once |
| **Tomorrow (Mon 14 Sep) morning** | Sit with **full release plan**: v2.2 close + v2.3 (20 Sep) merge/plan, weights, critical grouping, branches |

**Mahbub:** Owns deploy confidence — will not push until post-exclusion (or full) build is tested.  
**Ownership:** CCL/CCDL release ownership is **shared by relevant leads** (rotate as needed), not a single silent owner.

---

## 3. CCL Release v2.3 (20 Sep) — planning notes

### 3.1 Items discussed for 20 Sep train
| Area | Notes |
|------|--------|
| **Sales Notification** | ~60% QA done; ~40% additional menus remain — **keep on 20 Sep** (not forced into Wed) |
| **VAT Statement Report** | On next train; work **not started** in depth yet |
| **SPC / PCC** (sum products — affects VAT statement) | Next train; may assign help (e.g. Abdullah) |
| **Tolerance quantity receiving** | Discussed tying to MRR / Wed path vs **20 Sep** — final assignment to be locked in Mon morning plan |
| **Other Weight / Overweight** | Abdullah path; after current weight work → can help reports / C-process |
| **Bank account tab (Customer/Retailer)** | Appears “small” but **web + API + app** (+ list/view surfaces) — **not a one-liner**; needs **subtasks** and timeline; Fuad/app dependency |
| **Shibly** | Combo of Sales Notification fixes + possible pickup of 1–2 lighter items from Sohan’s load; own larger items toward **27 Sep** release |
| **C-process / inventory improvements** | Live/system hygiene tasks being written — may consume capacity even if “not CR” |

### 3.2 Capacity flags
- **Sohan** already loaded (~through 16–17 Sep) on MRR + reports — do not pile VAT/SPC without rebalance.  
- **Faisal (QA)** calendar looks empty in Jira but is **on the tail of every task** — need visible QA/subtask ownership.  
- **Stein** feedback / complex areas called out as reason some paths are slower than “small task” labels.

### 3.3 Cadence rule (agreed direction)
For **weekly** Sunday releases (and similarly for Wed releases):
1. Developers finish and hand to QA **at least 2 days before** release date.  
2. Those 2 days = **QA + infra only** — no feature coding for that release.  
3. **Thursday** (or mid-week declaration): honest call — ship / cut / defer.  
4. **Release day (e.g. Sunday):** final testing + infra only.  
5. Proportional for longer sprints — not literally “2 days” if cycle is 15 days; **ratio** of Dev vs QA time must be planned up front (Tue/Wed Dev complete model for weekly was proposed).

---

## 4. Engineering process — decisions & reminders

1. **Branch strategy (next release onward):** Group critical vs confident work; isolate risky/half-done features so **9/10 ready tasks are not blocked by 1**. Today’s pain = lesson already discussed Thursday but not implemented for v2.2.  
2. **Early risk call:** Do not wait until Sunday to say “won’t go.” Leads/devs/QA should know by mid-week (T+2 mindset). “Hard try” without early flag causes recurring Sunday hiccups.  
3. **Subtasks:** Break large tickets (MRR→bill→vendor return→inventory reports; bank tab→web/API/app/views) with **per-subtask dates** for visibility and man-hour tracking.  
4. **QA visibility in Jira:** Against each story, add **Test Case** work type / linked “is tested by” tasks (or free workaround) so standup can ask QA progress — Faisal must not be invisible until assign-at-end. Plugin preferred long-term; free link/subtask OK short-term.  
5. **Sunday morning lead habit:** Standup → lock **this week’s release list** early; don’t only scrub at end of week.  
6. **Attendance:** Sunday & Thursday team meetings are calendar-known — no-shows without notice not acceptable.  
7. **Dynamic coverage:** If someone is out (family/etc.), another teammate **takes over** release-critical work — respect personal issues but release must not sit idle.  
8. **Deadlines once published = fire:** Confusion → escalate immediately (Faiz / lead), don’t wait silently. Farooq/design phone dependency cited as anti-pattern.

---

## 5. Other products (Faisal track)

| Product | Status / action |
|---------|------------------|
| **Dugdugi** | Add this week’s release items today; playback / web-start confusion clarified — proceed on agreed plan; don’t wait in silence if deadline published |
| **MiME Health** | Same release hygiene; **Wave-2 / Sep 26** target → material to Faisal by **~24 Sep**; backend (billing etc.) can proceed even if UI incomplete; don’t leave Health “off” without raising priority conflict |
| **CG HRIS** | Sprint to prepare; prior target **10 Sep closed**; next major **1 Oct** (many subtasks); PO/CR proposal docs worked morning of meeting; CR mail already sent — Sohel silent = proceed |
| **Priority conflict** | CG HRIS high (MD recommendation / CVL double-shifted etc.) vs Health — raise issue early if Health cannot stay paused |

---

## 5b. MiME Connect (Jira `DO`) — this week release plan

> Live pull **14 Sep 2026**. Space: **DO · MiME Connect**. Cadence gap vs CCL: **v6.18 still has no `releaseDate`** — leads should set a weekly target (align with **Sun 20 Sep** or declare a mid-week cut).

### Recently closed
| Release | Date | Result |
|---------|------|--------|
| **MC Release v6.17** | 29 Aug | **12/12 Done — Released** |
| **MC Release v6.17.1** | **12 Sep** | **2/2 Done — Released** (MAC emergency balance **DO-5561**; corporate service line EOM **DO-5556**) |

### Current train — **MC Release v6.18** (this week focus)

| Metric | Value |
|--------|--------|
| Progress | **4/13 (30.8%)** |
| Release date in Jira | **None — must set** |
| Status mix | Ready for Deploy **2** · QA Testing **4** · Done **2** · To Do **5** |

#### A. Ready / Done on v6.18 (ship candidates)
| Key | Status | Assignee | Summary |
|-----|--------|----------|---------|
| [DO-5557](https://digicontc.atlassian.net/browse/DO-5557) | Ready For Deployment | Shihab | Balance check removed on bulk recharge preview |
| [DO-5519](https://digicontc.atlassian.net/browse/DO-5519) | Ready For Deployment | Shihab | Associate Portal — date range on Payment Undo Log |
| [DO-5477](https://digicontc.atlassian.net/browse/DO-5477) | Done | Mahbub | Radius/PPPoE username space → realtime graph |
| [DO-5566](https://digicontc.atlassian.net/browse/DO-5566) | Done | Saif | Bkash/Nagad/SSL PGW — Retry Posted button |

#### B. In QA on v6.18 (must clear this week for a 20 Sep-style cut)
| Key | Status | Assignee | Summary |
|-----|--------|----------|---------|
| [DO-5548](https://digicontc.atlassian.net/browse/DO-5548) | QA Testing | Shihab | **Dynamic OLT/ONU realtime mapping** (was Saif; large / multi-touch) |
| [DO-5576](https://digicontc.atlassian.net/browse/DO-5576) | QA Testing | Shihab | Simple NAS management — exclude OLT/POP/PON on NAS create/update *(created 14 Sep)* |
| [DO-5542](https://digicontc.atlassian.net/browse/DO-5542) | QA Testing | Shihab | Download customer data NAS/POP/PON/ONU \| FTTX |
| [DO-5546](https://digicontc.atlassian.net/browse/DO-5546) | QA Testing | Zahid | Associate Portal consolidated summary report |

#### C. Still To Do on v6.18
| Key | Assignee | Summary |
|-----|----------|---------|
| [DO-5264](https://digicontc.atlassian.net/browse/DO-5264) | Mahbub | **Cron job optimization** (Samy/Sohel class) |
| [DO-5578](https://digicontc.atlassian.net/browse/DO-5578) | Saif | Corporate invoice payment auto-settlement FIFO *(new 14 Sep)* |
| [DO-5575](https://digicontc.atlassian.net/browse/DO-5575) | Saif | KOTHON service visible on customer service line *(new 14 Sep)* |
| [DO-5550](https://digicontc.atlassian.net/browse/DO-5550) | Saif | Dashboard counts → comma-separated metrics |
| [DO-5359](https://digicontc.atlassian.net/browse/DO-5359) | Arman | Client router login from profile (MC + Associate) |

### Outside fixVersion but active this week (tag to v6.18 or cut)
| Key | Status | Assignee | Note |
|-----|--------|----------|------|
| [DO-5571](https://digicontc.atlassian.net/browse/DO-5571) | Ready For Deployment | Shihab | Remove duplicate sync button |
| [DO-5572](https://digicontc.atlassian.net/browse/DO-5572) | Ready For Deployment | Shihab | NAS list active/inactive coloring |
| [DO-5573](https://digicontc.atlassian.net/browse/DO-5573) | Ready For Deployment | Shihab | OLT/PON sync dropdown fix |
| [DO-5574](https://digicontc.atlassian.net/browse/DO-5574) | QA Testing | Shihab | OLT/PON sync download button |
| [DO-5570](https://digicontc.atlassian.net/browse/DO-5570) | Testing | Shihab | Test cases — OLT/PON Sync FTTX |
| [DO-5579](https://digicontc.atlassian.net/browse/DO-5579) | To Do | Mahbub | Test cases — Dynamic OLT/ONU *(new 14 Sep)* |
| [DO-5564](https://digicontc.atlassian.net/browse/DO-5564) / [DO-5563](https://digicontc.atlassian.net/browse/DO-5563) | To Do | Zahid | Test cases — Cron / Emergency balance |
| [DO-5565](https://digicontc.atlassian.net/browse/DO-5565) | To Do | Saif | Services tab log — bundle billable on/off |
| [DO-5568](https://digicontc.atlassian.net/browse/DO-5568) | To Do | Zahid | CR management portal test |

### Proposed plan for this week (14–20 Sep)
1. **Set `releaseDate` on MC Release v6.18** (recommend **Sun 20 Sep** to match weekly cadence, or declare an earlier cut if only Ready items ship).  
2. **Tag unversioned Ready/QA OLT-sync fixes (DO-5571–5574)** onto **v6.18** (or a hot **v6.18.1**) so they are not invisible.  
3. **Honest mid-week cut (by Wed 17 Sep):** what is Ready vs still QA/To Do — apply same CCL lesson (branch / don’t block Ready behind OLT/cron).  
4. **OLT/ONU (DO-5548)** — treat as critical path; no blind promise; subtasks + test cases (DO-5579) owned.  
5. **Cron (DO-5264)** — keep visible; if it won’t finish for 20 Sep, move to next version early.  
6. **Dev −2 / QA+infra** same rule as CCL for the chosen v6.18 date.

**Owners:** Mahbub (MC lead / deploy + cron + OLT test cases), Shihab (heavy QA load), Saif (new To Dos), Zahid (Associate report + test cases), Arman (router login).

Raw extract: `reports/_jira-mime-connect-week.json`

---

## 6. Action items

| # | Action | Owner | Due |
|---|--------|--------|-----|
| 1 | Finish **MRR Issue Found** fixes; hand to QA | Sohan | **15 Sep** (asap; lunch gate discussed) |
| 2 | Retest MRR + full v2.2 set; Ready for Deployment | Faisal | **15 Sep** |
| 3 | Deploy readiness / verification for v2.2 | Mahbub | **16 Sep** (if gate passed) |
| 4 | **Mon 14 Sep morning:** joint plan — v2.2 Wed ship + v2.3 20 Sep list, weights, branches, who picks what | Sharif + Faisal + Sohan + Mahbub + Faiz | **14 Sep AM** |
| 5 | From next cycle: **branch isolation** for risky vs ready work | CCL leads / Mahbub | Starting **v2.3 planning** |
| 6 | Enforce **Dev done = release date − 2 days** for weekly trains | All leads | Ongoing |
| 7 | Rebalance **20 Sep**: Sales Notification, VAT Statement, SPC/PCC, Tolerance, Other Weight; Shibly/Abdullah help | Sharif / Faisal | Lock **14 Sep AM** |
| 8 | Break large tasks into **subtasks + dates**; bank-account CR with web/API/app split | Leads + assignees | This week |
| 9 | Jira: QA/test-case linkage (subtask or “is tested by”) | Faisal + leads | This week |
| 10 | Dugdugi + MiME Health **this-week release lists** cleaned in Jira | Faisal | **13–14 Sep** |
| 11 | MiME Health Wave-2 backend path toward **26 Sep** (hand to QA ~24 Sep) | Faisal / Health squad | Through **24–26 Sep** |
| 12 | CG HRIS Oct 1 sprint readiness | Faisal | Ongoing |
| 13 | Attendance reminder — Sunday/Thursday sync mandatory | All | Immediate |
| 14 | **MC:** set **releaseDate on v6.18**; tag unversioned Ready/QA (DO-5571–5574 et al.) | Mahbub | **14–15 Sep** |
| 15 | **MC:** mid-week honest cut — Ready vs OLT/cron/To Do for v6.18 | Mahbub + Shihab + Saif | **Wed 17 Sep** |
| 16 | **MC:** OLT (DO-5548) + cron (DO-5264) — revised dates if not for 20 Sep | Mahbub | **17 Sep** |

---

## 7. Release calendar (as left at end of meeting + Jira)

| Release | Date | Intent |
|---------|------|--------|
| **CCL v2.2** | **Wed 16 Sep** (deferred from Sun 13) | Full board including MRR **if** QA clear by 15 Sep |
| **CCL v2.3** | **Sun 20 Sep** | Sales Notification, VAT/SPC track, etc.; Dev handoff ~16 Sep |
| **MC v6.17.1** | **12 Sep** | **Shipped** (emergency balance + corporate service line) |
| **MC v6.18** | **TBD — set this week** (suggest **20 Sep**) | OLT/NAS/FTTX + Ready items; cron/new To Dos may slip to next |
| Later (e.g. **27 Sep**) | Shibly larger CCL items | As already versioned |

*Exact CCL ticket moves (Tolerance / VAT / SPC assignees) to be finalized in the **Monday morning** planning sit-down — not fully locked in the Sunday transcript.*

---

## 8. One-line close

**v2.2 did not ship Sunday because MRR Issue Found + shared branch made a safe partial deploy impractical.** Team targets **Wednesday 16 Sep** for full v2.2 under a hard QA gate, keeps **20 Sep** for v2.3, and commits to **earlier cut calls, branching, and Dev−2 / QA+infra release discipline**. **MiME Connect v6.17.1 is out (12 Sep); v6.18 is the live train (~31% done) and needs a weekly releaseDate + hygiene on unversioned Ready work.**

---

*Prepared from Sunday 13 Sep 2026 Leads Sync transcript + Jira DO pull 14 Sep 2026. Paste into Calendar → Weekly Leads Sync (13 Sep) → Minutes.*
