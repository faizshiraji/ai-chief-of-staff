#!/usr/bin/env python3
"""Import Google Contacts CSV into AI Chief Assistant via /api/contacts."""

import csv
import json
import sys
import urllib.error
import urllib.request
from base64 import b64encode

CSV_PATH = "stardust_contact_v1.csv"
API_BASE = "http://localhost:8083"
AUTH = ("admin", "changeme")

TITLE_PRIORITY = (
    (1, ("vice president", "president", "ceo", "chief ", "director")),
    (2, ("manager", "lead", "head ")),
    (4, ("intern", "office assistant", "driver", "line man", "technician", "helper")),
)


def first_value(row, keys):
    for key in keys:
        value = (row.get(key) or "").strip()
        if value:
            return value
    return ""


def parse_name(row):
    name = first_value(row, ("First Name", "File As"))
    if name.startswith("STARDUST | "):
        name = name[len("STARDUST | ") :]
    return name.strip()


def infer_priority(title):
    title_lower = (title or "").lower()
    for priority, keywords in TITLE_PRIORITY:
        if any(keyword in title_lower for keyword in keywords):
            return priority
    return 3


def load_contacts(path):
    contacts = []
    seen = set()

    with open(path, newline="", encoding="utf-8-sig") as handle:
        for row in csv.DictReader(handle):
            name = parse_name(row)
            if not name:
                continue

            email = first_value(
                row,
                ("E-mail 1 - Value", "E-mail 2 - Value", "E-mail 3 - Value"),
            )
            phone = first_value(
                row,
                (
                    "Phone 1 - Value",
                    "Phone 2 - Value",
                    "Phone 3 - Value",
                    "Phone 4 - Value",
                    "Phone 5 - Value",
                ),
            )
            if not email and not phone:
                continue

            dedupe_key = (email.lower(), phone)
            if dedupe_key in seen:
                continue
            seen.add(dedupe_key)

            title = first_value(row, ("Organization Title",))
            department = first_value(row, ("Organization Department",))

            contacts.append(
                {
                    "name": name,
                    "email": email or None,
                    "phone": phone or None,
                    "priority": infer_priority(title),
                    "role": title or None,
                    "relationship": "colleague",
                    "tags": department or None,
                }
            )

    return contacts


def post_contact(contact):
    payload = json.dumps(contact).encode("utf-8")
    token = b64encode(f"{AUTH[0]}:{AUTH[1]}".encode()).decode()
    request = urllib.request.Request(
        f"{API_BASE}/api/contacts",
        data=payload,
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Basic {token}",
        },
        method="POST",
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.loads(response.read().decode())


def main():
    csv_path = sys.argv[1] if len(sys.argv) > 1 else CSV_PATH
    contacts = load_contacts(csv_path)
    print(f"Importing {len(contacts)} contacts from {csv_path}...")

    created = 0
    failed = []

    for contact in contacts:
        try:
            post_contact(contact)
            created += 1
            if created % 25 == 0:
                print(f"  {created}/{len(contacts)}...")
        except urllib.error.HTTPError as error:
            body = error.read().decode(errors="replace")
            failed.append((contact["name"], error.code, body))
        except Exception as error:  # noqa: BLE001
            failed.append((contact["name"], "error", str(error)))

    print(f"Done. Created {created} contacts.")
    if failed:
        print(f"Failed {len(failed)}:")
        for name, code, detail in failed[:10]:
            print(f"  - {name}: {code} {detail[:120]}")


if __name__ == "__main__":
    main()
