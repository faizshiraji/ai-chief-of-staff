#!/usr/bin/env python3
"""Import Google Contacts CSV export into ai_assistant.contacts table."""

import csv
import re
import sys
from pathlib import Path


def get_labeled_value(row: dict, prefix: str, max_n: int) -> str:
    for i in range(1, max_n + 1):
        value = (row.get(f"{prefix} {i} - Value") or "").strip()
        if value:
            return value
    return ""


def get_office_phone(row: dict) -> str:
    for i in range(1, 6):
        label = (row.get(f"Phone {i} - Label") or "").strip().lower()
        value = (row.get(f"Phone {i} - Value") or "").strip()
        if value and label == "office":
            return normalize_phone(value)
    return normalize_phone(get_labeled_value(row, "Phone", 5))


def get_phone_numbers(row: dict) -> tuple[str, str]:
    office = ""
    personal = []
    fallback = []
    for i in range(1, 6):
        label = (row.get(f"Phone {i} - Label") or "").strip().lower()
        value = (row.get(f"Phone {i} - Value") or "").strip()
        if not value:
            continue
        normalized = normalize_phone(value)
        if not normalized:
            continue
        if label == "office" and not office:
            office = normalized
        elif label == "personal":
            personal.append(normalized)
        else:
            fallback.append(normalized)

    primary = office or (fallback[0] if fallback else "") or (personal[0] if personal else "")
    extras = []
    for number in personal + fallback:
        if number != primary and number not in extras:
            extras.append(number)
    return primary, ",".join(extras)[:512]


def normalize_phone(raw: str) -> str:
    if not raw:
        return ""
    digits = re.sub(r"[^\d+]", "", raw)
    if digits.startswith("+"):
        return digits
    if digits.startswith("880"):
        return f"+{digits}"
    if digits.startswith("0"):
        return f"+88{digits}"
    return digits


def clean_name(raw: str) -> str:
    name = raw.strip()
    prefix = "STARDUST | "
    if name.upper().startswith(prefix.upper()):
        name = name[len(prefix):].strip()
    return name


def infer_priority(title: str) -> int:
    t = title.lower()
    if any(k in t for k in ("vice president", "ceo", "president", "director", "chief")):
        return 1
    if any(k in t for k in ("manager", "lead")):
        return 2
    if any(k in t for k in ("intern", "assistant", "junior", "driver", "line man")):
        return 4
    return 3


def build_tags(row: dict) -> str:
    parts = []
    dept = (row.get("Organization Department") or "").strip()
    org = (row.get("Organization Name") or "").strip()
    emp_id = (row.get("Custom Field 1 - Value") or "").strip()
    if dept:
        parts.append(dept)
    if org and org not in parts:
        parts.append(org)
    if emp_id:
        parts.append(f"id:{emp_id}")
    tags = ",".join(parts)
    return tags[:255]


def sql_escape(value: str) -> str:
    return value.replace("\\", "\\\\").replace("'", "''")


def main() -> int:
    csv_path = Path(sys.argv[1] if len(sys.argv) > 1 else "stardust_contact_v1.csv")
    out_path = Path(sys.argv[2] if len(sys.argv) > 2 else "/tmp/stardust_contacts_import.sql")

    rows = []
    with csv_path.open(newline="", encoding="utf-8-sig") as f:
        for row in csv.DictReader(f):
            raw_name = (row.get("First Name") or "").strip()
            email = get_labeled_value(row, "E-mail", 3)
            phone, additional_phones = get_phone_numbers(row)
            if not raw_name and not email and not phone and not additional_phones:
                continue

            name = clean_name(raw_name) if raw_name else (email.split("@")[0] if email else phone)
            role = (row.get("Organization Title") or "").strip() or None
            priority = infer_priority(role or "")
            tags = build_tags(row)

            rows.append(
                {
                    "name": name[:255],
                    "email": (email[:255] if email else None),
                    "phone": (phone[:255] if phone else None),
                    "phones": (additional_phones or None),
                    "priority": priority,
                    "role": (role[:255] if role else None),
                    "relationship": "team",
                    "tags": tags or None,
                }
            )

    lines = [
        "SET NAMES utf8mb4;",
        "DELETE FROM contacts;",
    ]
    for r in rows:
        cols = []
        vals = []
        for key in ("name", "email", "phone", "phones", "priority", "role", "relationship", "tags"):
            val = r[key]
            if val is None:
                continue
            cols.append(key)
            if key == "priority":
                vals.append(str(val))
            else:
                vals.append(f"'{sql_escape(str(val))}'")
        cols.extend(["active", "starred"])
        vals.extend(["1", "0"])
        lines.append(f"INSERT INTO contacts ({', '.join(cols)}) VALUES ({', '.join(vals)});")

    out_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Wrote {len(rows)} contacts to {out_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
