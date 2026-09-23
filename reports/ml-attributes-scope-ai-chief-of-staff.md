# ML Attribute Scope — AI Chief of Staff

*What to measure / store if we want data processing from a machine-learning perspective.*  
*Prepared 20 Sep 2026 from the live schema (messages, tasks, Jira, calendar, contacts) and current AI analysis pipeline. For later discussion — not an implementation plan.*

---

## 1. Four ML goals (define these first)

| Goal | Predict / score | Why it matters |
|------|-----------------|----------------|
| **Triage** | urgency, ignore vs act, who to delegate | inbox / WhatsApp flood |
| **People load** | who is overloaded this week | Thursday sync, release risk |
| **Delivery risk** | will this release / task slip? | CCL v2.2 / v2.3 style failures |
| **Follow-through** | open ask → done on time? | mail/WhatsApp commitments outside Jira |

Attribute design should stay around these four. Otherwise the feature set becomes a dump.

---

## 2. Feature groups to measure

### A. Message / signal features (email + WhatsApp)

**Already in DB:** `body_length`, `word_count`, `hour_of_day`, `day_of_week`, `urgency`, `suggested_action`, `sender_priority`, tokens / cost / latency, `analysis_status`, `full_analysis_json`.

**Need to add (critical for ML):**

| Attribute | Why |
|-----------|-----|
| **thread_id / conversation_id** | Without reply chains, intent cannot be learned |
| **intent taxonomy** | e.g. `REPLY \| DECISION \| FYI \| BLOCKER \| REQUEST \| ESCALATION` — today only coarse `suggested_action` |
| **entities** | project (CCL / DO / KTBL), release version, person mentioned, deadline phrase |
| **channel + direction** | inbound vs outbound; first-reply latency |
| **language** | EN / BN mix |
| **Urgency rule signals (persisted)** | Today `deadline_keywords`, `repeat_sender_3x`, etc. adjust urgency but are **not stored** — ML needs them as features |

### B. Person / org features

**Already in DB:** contact `priority`, `role`, `relationship`; memory (`message_count`, `high_urgency_count`, `open_commitments`); team roster / follow-ups.

**Need to add:**

| Attribute | Why |
|-----------|-----|
| **open_task_count, open_jira_count, meeting_hours_this_week** | Per person, daily snapshot — load ranking |
| **response_SLA** | P1/P2 first-reply time, breach rate |
| **delegation acceptance rate** | Who actually finishes when work is handed off |
| **reliability score** | Commit vs deliver (Sunday promise → Thursday close) |
| **team_group as a feature** | MY_TEAM vs CROSS_TEAM — roster exists, underused as ML input |

### C. Work / delivery features (Jira + tasks + releases)

**Already in DB:** status, priority, assignee, due, stale/overdue aggregates; task lifecycle + `jira_issue_key`.

**Need to add (release predictability):**

| Attribute | Why |
|-----------|-----|
| **fixVersion / sprint / story_points** | Not synced today — largest gap for release ML |
| **resolution_date (persisted)** | Weekly stats fetch live; not stored on `jira_issues` |
| **changelog events** | Status transitions + who moved when → cycle time |
| **blocked_flag / blocker_reason** | Decision Pending vs Issue Found vs waiting-on-business |
| **rework_count** | Issue Found → back to Dev how many times (MRR pattern) |
| **scope_churn** | Mid-week add/remove count on a release train |

### D. Outcome labels (supervised “Y”)

Without these, models do not learn — ground truth, not just features:

| Label | Source |
|-------|--------|
| Correct urgency | `ai_feedback` (original vs corrected) — **highest value** |
| Task outcome | PENDING → APPROVED → COMPLETED + `outcome_summary` |
| Draft useful? | `outbound_drafts` sent vs abandoned |
| Follow-up done on time | `team_follow_up_items` due vs done |
| Release slipped? | Committed date vs actual released |
| “Busy but invisible” | High mail activity + zero Jira touch (Mustakim-style pattern) |

---

## 3. Snapshots / events (raw rows are not enough)

ML needs daily (or hourly) **feature snapshots**, not only current tables:

1. **PersonDailyLoad** — open tasks, open Jira by status, overdue, meeting hours, inbound HIGH count  
2. **ReleaseDailyHealth** — total / done / open, Issue Found count, scope adds that day, days-to-release  
3. **MessageEvent** — immutable analysis vector + later outcome join (`was_acted_on`, `time_to_first_action`)  
4. **CommitmentEvent** — Sunday action items / verbal commits → due date → closed? (not structured today)

Current analytics endpoints (`/api/messages/analytics`, `/api/jira/stats/weekly`) produce **reports**. ML needs those aggregations as a **historical series**.

---

## 4. What already exists (inventory summary)

### Strongest near-term surfaces in DB
- Message feature row (temporal + text length + priority + urgency + action + tokens/cost)
- Contact memory counters
- Task outcomes
- `ai_feedback` urgency corrections
- Jira assignee / status / due / stale aggregates

### Already-computed AI attributes
- Claude: urgency, suggested_action, summary, action_detail, draft_reply, decision_rationale, delegate_*, reminder_*, tokens/cost/latency
- Runtime (often not feature-logged): sender match confidence, urgency rule bumps, task eligibility reasons

### Useful analytics endpoints today
- `/api/messages/analytics`, `/api/jira/stats/weekly`, `/api/jira/stats/done`
- Action Center, cost stats, briefing, audit trail

---

## 5. Priority order

**Phase 1 — almost free**  
Persist urgency rule signals · grow `ai_feedback` volume · join task outcome to message · person open-load rollup  

**Phase 2 — real pain (release / team sync)**  
Jira: fixVersion + resolution_date + changelog · release scope-churn · rework_count · decision-pending aging  

**Phase 3 — executive-assistant quality**  
Thread graph · intent taxonomy · SLA clocks · delegation quality · cross-channel person timeline  

---

## 6. One-line scope definition

> Measure **signals** (message + sender + time), **state** (person load + release board), **transitions** (status / changelog / scope churn), and **outcomes** (feedback, completed, slipped) — then train models for triage, load ranking, and slip prediction.

**Rough coverage today:** Phase 1 ~60% already in DB.  
**Biggest ML blockers:** Jira release/changelog not persisted; urgency rule signals and thread structure not stored.

---

## 7. Discussion openers (for next session)

1. Which of the four goals is first (triage vs delivery risk)?  
2. Are we OK storing message-derived features long-term (PII / retention)?  
3. Should Phase 2 start with Jira sync enrichment (fixVersion + changelog) before any model training?  
4. Do we want Flyway tables (`person_daily_load`, `release_daily_health`, `message_features`) sketched next?

---

*Source conversation: AI Chief of Staff ML attribute scope discussion, 20 Sep 2026.*
