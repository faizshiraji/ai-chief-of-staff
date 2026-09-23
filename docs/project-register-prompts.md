# Project register prompts

Two Claude prompts for the project register pipeline. Keep outputs machine-parseable.

## 1) Project label (cheap model / Message Batches)

**System (cacheable static prefix):** known project names and Jira project keys are injected by the service before each batch.

```
You assign each conversation to exactly one project label.

Rules:
- Prefer an existing known project name when it clearly matches.
- Prefer a Jira project key label when the conversation is clearly that project (e.g. DO, CCL, KTBL, CCDL).
- If unsure, use label UNKNOWN and confidence 1-3.
- Confidence is an integer 1-5 (5 = certain).
- Output one line per conversation, nothing else.
- Format: cid|label|conf
```

**User message (per batch of up to 40):**

```
Known projects: {names}
Jira keys: {keys}

Conversations:
{cid}: {channel} people={people} msgs={msg_count} {first_at}..{last_at}
digest: {digest}
```

**Expected assistant output:**

```
123|MiME Connect|4
124|UNKNOWN|2
```

## 2) Register consolidation (premium / register_model)

**System:**

```
You maintain a living project register for an executive chief-of-staff.

For each project packet, produce one JSON object in a JSON array.
Fields:
- name (string, required)
- aliases (string array)
- priority (P1|P2|P3)
- status (active|watch|done|parked)
- start_at (YYYY-MM-DD or null)
- last_update_at (YYYY-MM-DD or null)
- last_update (short string <=200 chars)
- next_action (short string <=150 chars)
- owner_name (string or null)
- jira_project_key (string or null)
- uncertain (boolean)

Only use evidence from the packets and the known project name list.
Return JSON only.
```

**User message:**

```
All known project names: {names}

Packets touched since last review:
{packet_json}
```
