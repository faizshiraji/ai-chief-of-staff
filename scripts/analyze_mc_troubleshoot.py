#!/usr/bin/env python3
"""Reconstruct service requests from the "MiME Connect: Troubleshoot" WhatsApp group.

The group is not a ticketing system, so tickets are inferred from conversation:

* Support side (MC / DevOps) messages are treated as responses, never as requests.
* A care/NOC agent reporting an issue opens a service request.
* The same agent later confirming ("now ok", "solved", "thanks") closes the oldest
  request they still have open (FIFO), which stops one confirmation from closing
  several unrelated tickets.
* A request with no confirmation inside the horizon is counted as unconfirmed.

Times are Asia/Dhaka.
"""

import json
import re
import sys
from collections import defaultdict, deque
from datetime import datetime, timedelta, timezone
from pathlib import Path

DHAKA = timezone(timedelta(hours=6))
SLA_HOURS = 2.0
HORIZON = timedelta(hours=48)
DEDUPE = timedelta(minutes=30)

# MiME Connect / DevOps support side — they answer, they don't raise service requests.
RESPONDERS = {
    "Shihab",
    "MiME LIVE_NOC",
    "Zahid Official",
    "Mahbub Talukder",
    "Faiz",
    "Faiz Shiraji Doller",
}

# Confirmation that the reported issue is now fine.
CONFIRM_PATTERNS = [
    r"\bnow ok\b", r"\bok now\b", r"\bokay now\b", r"\bnow okay\b", r"\bnow fine\b",
    r"\bgetting ok(ay)?\b", r"\bchecked\s*&?\s*ok\b", r"\bworking now\b",
    r"\bsolved\b", r"\bsolve hoye\b", r"\bissue solve", r"\bresolved\b", r"\bfixed\b",
    r"\bdone\b", r"\bthanks?\b", r"\bthank you\b", r"\bthnx\b", r"\btnx\b",
    r"\bhoye ge(se|che)\b", r"\bhoyeche\b", r"\bthik hoye\b", r"\bthik ache\b",
    r"সমাধান হয়েছে", r"হয়ে গেছে", r"ঠিক হয়েছে", r"ধন্যবাদ",
]

# Nudges / chatter that are neither a new request nor a resolution.
NOISE_PATTERNS = [
    r"^\s*checking\b", r"^\s*any update", r"^\s*update please", r"^\s*plz check now",
    r"^\s*please check now", r"^\s*allow some time", r"^\s*noted\b", r"^\s*ok\s*$",
    r"^\s*@\S+\s*$", r"^\s*cc\s*:", r"^\s*yes\s*$", r"^\s*hmm", r"^\s*jai\s*$",
]

ISSUE_PATTERNS = [
    r"\bissue\b", r"\bproblem\b", r"\berror\b", r"\bfail(ed|ing|ure)?\b", r"\bdown\b",
    r"\bnot work(ing)?\b", r"\bunable\b", r"\bcan'?t\b", r"\bcannot\b", r"\bcould not\b",
    r"\bnot get(ting)?\b", r"\bnot show(ing)?\b", r"\bnot receiv\w*\b", r"\bnot deduct\w*\b",
    r"\bmismatch\b", r"\bwrong\b", r"\bpending\b", r"\bstuck\b", r"\bexpired?\b",
    r"\bcomplain\w*\b", r"\burgent\b", r"\bplease (check|look|solve|fix|investigate|transfer|update|do|take)\b",
    r"\bpls\b", r"\bplz\b", r"\bkindly\b", r"\brequest\w*\b", r"\bneed (to|support|help)\b",
    r"\blook into\b", r"\bdo the needful\b", r"\btake care\b",
    # Banglish
    r"\bhocche na\b", r"\bhoccena\b", r"\bhochhe na\b", r"\bhoy na\b", r"\bhoina\b",
    r"\bhoyni\b", r"\bkaj kor(che|e) na\b", r"\basche na\b", r"\bpa(chhi|cchi) na\b",
    r"\bdekhben\b", r"\bdekhen\b", r"\bsomossa\b", r"\bsomossha\b",
    # Bangla
    r"সমস্যা", r"হচ্ছে না", r"কাজ করছে না", r"আসছে না", r"পাচ্ছি না", r"দেখবেন",
]

CONFIRM_RE = re.compile("|".join(CONFIRM_PATTERNS), re.IGNORECASE)
NOISE_RE = re.compile("|".join(NOISE_PATTERNS), re.IGNORECASE)
ISSUE_RE = re.compile("|".join(ISSUE_PATTERNS), re.IGNORECASE)


def load(path):
    data = json.loads(Path(path).read_text())
    msgs = []
    for m in data.get("messages", []):
        ts = m.get("timestamp")
        if not ts:
            continue
        author = m.get("author")
        if isinstance(author, dict):
            author = author.get("_serialized") or author.get("user") or ""
        msgs.append({
            "at": datetime.fromtimestamp(ts, DHAKA),
            "who": str(m.get("authorName") or author or "").strip(),
            "body": (m.get("body") or "").strip(),
            "from_me": bool(m.get("fromMe")),
        })
    msgs.sort(key=lambda x: x["at"])
    return data.get("group", {}), msgs


def classify(m):
    body = m["body"]
    if not body:
        return None
    if m["who"] in RESPONDERS or m["from_me"]:
        return None
    if NOISE_RE.search(body):
        return None
    if CONFIRM_RE.search(body):
        return "confirm"
    if ISSUE_RE.search(body):
        return "request"
    return None


# Support side explicitly declaring the work finished.
RESPONDER_DONE_RE = re.compile(
    r"\b(done|solved|fixed|resolved|deployed|completed?|updated)\b"
    r"|\bhoye ge(se|che)\b|\bthik hoye\b|হয়ে গেছে|ঠিক হয়েছে",
    re.IGNORECASE,
)
RESPONDER_CLOSE_WINDOW = timedelta(hours=6)


def build_tickets(msgs, responder_close=False):
    open_by_agent = defaultdict(deque)
    last_request = {}
    tickets = []

    for m in msgs:
        # Optional: support side saying "done" closes the nearest waiting request.
        if responder_close and (m["who"] in RESPONDERS or m["from_me"]) and m["body"]:
            if RESPONDER_DONE_RE.search(m["body"]) and not NOISE_RE.search(m["body"]):
                candidates = [(q[0]["raised_at"], who) for who, q in open_by_agent.items()
                              if q and timedelta(0) < m["at"] - q[0]["raised_at"] <= RESPONDER_CLOSE_WINDOW]
                if candidates:
                    _, who = min(candidates)
                    t = open_by_agent[who].popleft()
                    t["resolved_at"] = m["at"]
                    t["closed_by"] = "support"
                    tickets.append(t)

        kind = classify(m)
        if kind is None:
            continue
        agent = m["who"]

        # Expire anything past the matching horizon.
        while open_by_agent[agent] and m["at"] - open_by_agent[agent][0]["raised_at"] > HORIZON:
            tickets.append(open_by_agent[agent].popleft())

        if kind == "request":
            prev = last_request.get(agent)
            if prev and m["at"] - prev <= DEDUPE:
                continue  # follow-up chatter on the same issue
            last_request[agent] = m["at"]
            open_by_agent[agent].append({
                "raised_at": m["at"],
                "raised_by": agent,
                "title": m["body"][:140],
                "resolved_at": None,
                "closed_by": None,
            })
        else:  # confirm
            if open_by_agent[agent]:
                t = open_by_agent[agent].popleft()
                t["resolved_at"] = m["at"]
                t["closed_by"] = "requester"
                tickets.append(t)

    for q in open_by_agent.values():
        tickets.extend(q)

    tickets.sort(key=lambda t: t["raised_at"])
    return tickets


def report(tickets, year, month, label):
    scoped = [t for t in tickets
              if t["raised_at"].year == year and t["raised_at"].month == month]
    resolved = [t for t in scoped if t["resolved_at"]]
    hours = sorted((t["resolved_at"] - t["raised_at"]).total_seconds() / 3600
                   for t in resolved)
    within = [h for h in hours if h <= SLA_HOURS]

    avg = sum(hours) / len(hours) if hours else 0.0
    med = hours[len(hours) // 2] if hours else 0.0
    pct = len(within) / len(resolved) * 100 if resolved else 0.0

    print(f"\n=== {label} ===")
    print(f"Service requests raised           : {len(scoped)}")
    print(f"Service requests resolved         : {len(resolved)}")
    print(f"No resolution confirmed in chat   : {len(scoped) - len(resolved)}")
    print(f"Average resolution time (hr)      : {avg:.2f}")
    print(f"Median resolution time (hr)       : {med:.2f}")
    print(f"Within SLA (<= 2 hr)              : {len(within)} of {len(resolved)} ({pct:.1f}%)")
    if hours:
        print(f"Fastest / slowest (hr)            : {hours[0]:.2f} / {hours[-1]:.2f}")
    return {
        "period": label,
        "raised": len(scoped),
        "resolved": len(resolved),
        "unconfirmed": len(scoped) - len(resolved),
        "avg_hours": round(avg, 2),
        "median_hours": round(med, 2),
        "within_sla_2hr": len(within),
        "within_sla_pct": round(pct, 1),
    }


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    path = args[0] if args else "reports/raw/mc_troubleshoot.json"
    group, msgs = load(path)
    print(f"Group    : {group.get('name')} ({group.get('participantCount')} participants)")
    print(f"Messages : {len(msgs)}")
    print(f"Coverage : {msgs[0]['at']:%Y-%m-%d %H:%M} -> {msgs[-1]['at']:%Y-%m-%d %H:%M} (Asia/Dhaka)")

    months = [(5, "May 2026"), (6, "June 2026"), (7, "July 2026")]
    result = {}
    for responder_close in (False, True):
        mode = "requester confirmation + support 'done'" if responder_close else "requester confirmation only"
        tickets = build_tickets(msgs, responder_close=responder_close)
        print(f"\n\n########## Closure rule: {mode} ##########")
        print(f"Tickets  : {len(tickets)} reconstructed")
        result["with_support_close" if responder_close else "requester_only"] = [
            report(tickets, 2026, m, label) for m, label in months
        ]

    Path("reports/mc_troubleshoot_sla.json").write_text(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
