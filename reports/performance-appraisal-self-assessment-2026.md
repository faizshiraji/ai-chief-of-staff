# Performance Appraisal — Self-Assessment

**Name:** Faiz Shiraji  
**Designation:** Lead, Software Engineering & DevOps  
**Organization:** Stardust Telecom Limited  
**Date of Joining:** 15 February 2026  
**Review Period:** 15 February 2026 – 10 August 2026 (~6 months)  
**Reporting Manager:** _[Please fill]_  

---

## How this draft was prepared

This self-assessment was prepared using operational evidence from your AI Chief of Staff system for the review window:

| Source | Volume in period (approx.) |
|--------|----------------------------:|
| Exchange / email messages | ~2,068 |
| WhatsApp messages ingested | ~3,607 |
| Action / follow-up tasks tracked | ~364 |
| Calendar events | significant meeting load May–Aug (Product, ERP, Support, Training) |

**Important:** Email/WhatsApp/calendar evidence shows issues, projects, and forums you were **involved in or accountable for**. Please review each bullet, adjust ownership language where a teammate led delivery, and add any outcomes not visible in mail/chat (e.g. exact go-live dates, headcount mentored, measurable SLAs).

---

## Executive summary (optional opener for your form)

In my first six months as Lead, Software Engineering & DevOps, I focused on stabilizing and advancing Stardust’s product and enterprise platforms—especially **MiME Connect / MiME ecosystem**, **CCPLC & CCDL ERP programs**, and **DevOps reliability**—while building clearer coordination between engineering, business, and support stakeholders.

Across the period I contributed to:

- ERP **go-live / data-migration / UAT / hypercare** cycles for CCPLC/CCDL-aligned programs  
- Continuous **MiME Connect** change requests, billing integrity, and operational support  
- Cross-product initiatives including **MiME Health integration on MiME Go**, sales/mobile app distribution readiness, and module UAT (VAT & Delivery, Inventory/Task Management, dashboards)  
- Hands-on **incident and infrastructure** response (failover/performance, monitoring alerts, certificates, access/VPN/DNS, lab/network blockers)  
- Establishing **operating rhythm**: Product Management forums, weekly strategy sprints, support-ticket reviews, and MiME Connect training sessions  

---

## 1. Month-wise Work Highlights (Feb–Aug 2026)

### February 2026 (joining month: onboarding + ownership ramp-up)

**Context:** Joined mid-month and immediately engaged in live commercial/engineering threads.

**Highlights**
- Took ownership of ongoing **CCDL Go-Live planning** aligned with the CCPLC-ERP model; participated in module-wise project status tracking for CCDL phase work.  
- Engaged on **CPHL ERP development & AMC proposal** discussions and related commercial/technical alignment.  
- Supported **MiME Connect** operational integrity topics (reseller floor-cost notifications, BW update calculation mismatches, billing-date corrections, activity-log requirements).  
- Contributed to **DevOps operating topics**: monthly provisional sales reporting cycle, team restructure / line-supervisor updates, Docker Swarm ingress/network bottleneck escalation.  
- Participated in early **ERP enhancement** discussions (e.g. contract manufacturing incorporation, transport maintenance PCN reminders, money-receipt report redesign for CCL/CCDL).  

**Outcome framing (suggested):** Rapidly assumed end-to-end visibility across ERP + MiME + DevOps portfolios and became an active decision/escalation node for business-critical requests.

---

### March 2026 — Go-Live Readiness & Platform Hardening

Took ownership of my first company-wide stakeholder communication and the architecture case for the cluster migration, while closing basic engineering gaps — source control, secure remote access, and certificate hygiene — under compressed Ramadan hours and ahead of formal infrastructure handover.

- Delivered my **first independent, company-wide operational communication** with the pre-Eid support roster, setting the coverage pattern later repeated at Eid-ul-Adha.
- **Led planning and preparation for MiME Connect's Docker Swarm cluster migration**, converting a live *Swarm ingress failure and network bottleneck* escalation into a defined migration approach, and proving readiness on the test cluster before committing to a cutover window.
- Positioned myself inside the **CCDL ERP go-live plan** built on the proven CCPLC-ERP model, including the primary/secondary server failover and live-server performance issues that shaped the go-live design.
- Established a **source-control foundation** for the team by securing VM allocation for a local Git repository.
- Closed the **secure remote access gap** for DevOps — a reliable VPN solution covering macOS and Linux, plus proper DevOps account provisioning, replacing an unreliable arrangement that was blocking the team.
- Restored **platform hygiene** on public-facing services through DNS configuration for `mimebd.com` and the `cg-bd.com` SSL certificate renewal for 2026–2027.
- Built working command of recurring **MiME Connect commercial and billing issues** — LISP parent–child note-sheet configuration, February closing variances, NTTN floor-cost panel errors, and bandwidth-upgrade disputes — which became the basis for the clubbing and data-integrity work I later closed.
- Contributed to **ERP scope and quality** through VAT & Delivery Module UAT, contract-manufacturing incorporation, and the LC Reports / Inventory Reports development proposal.
- Unblocked the **Kothon mobile build** after repeated app-store rejections.

---

### April 2026

**Context:** Infra ownership started **17 April**. ~395 emails / ~214 WhatsApp.

**Achievements**
- Led MiME Connect’s **first full-system migration to a Docker Swarm cluster (19 April)** — overnight with the team; cutover completed successfully (execution of March planning).
- Closed **clubbing-related accounting issues** by working directly with **Accounts and the MC team** so invoice/collection mismatches could be settled.
- Took over **infrastructure operations** after manager handover (17 April) and kept live services moving (DNS, MikroTik/access, monitoring, ERP server relocation).
- Unblocked **sales-app store publishing** by coordinating Play Store / App Store access for the sales app upload.
- Kept **CCDL ERP 2nd-phase go-live / data migration** moving in parallel with live-system corrections.

**Leadership**
- Owned the overnight cluster cutover as first production delivery under new infra accountability.
- Acted as the bridge between finance and MiME Connect so clubbing issues did not stall between two teams.
- Set the working rhythm with DevOps/MC on sprint trackers, live-deploy windows, and access/credential hygiene.

---

### May 2026 — Post-Migration Stabilization & Platform Foundations

Converted the April cluster cutover into a stable production platform, took control of the MiME Connect change pipeline, and put the monitoring, lab, and support foundations in place that the DevOps team now runs on.

- Stabilized **MiME Connect on the new Docker Swarm cluster** after the April cutover — restored service across cluster nodes, corrected clusterized IP and live credentials, and delivered **Scheduled Release V6.12** on the committed date.
- Owned the **MC Portal outage escalation** end to end — responded to the business the same day it was raised and drove the incident through to confirmed closure.
- Took control of the **MiME Connect change pipeline**, verifying and confirming the consolidated CR list and pending-requirements backlog so development priorities became agreed and traceable instead of ad hoc.
- Turned a **BTRC / IIG invoice reconciliation gap** from a recurring finance dispute into a scoped **MiME Connect product feature**, taken forward with a dedicated design session.
- Set the **observability direction** after New Relic by producing and circulating an observability server plan, and improved **monitoring-alert guidance** for MiME Connect.
- Backed the DevOps team's **PyCave network lab** from request through build — connectivity, OLT/ONU/PON setup, wall-mounted rack, and a dedicated MiME Connect monitoring screen.
- Sustained **support performance under load**: ~87% of confirmed service requests in the MiME Connect Troubleshoot channel closed within the 2-hour SLA, at a median well under 20 minutes.
- Kept **CCDL ERP 2nd-phase data migration** moving in parallel with live production fixes (loading slip, weight scale, pilot data reset) and **ERP VPN access**.
- Unblocked product delivery — Play Store / App Store access for the sales app, **MiME Life PRD v2** review, associate-portal reward-package fix, and the website lead-capture failure.
- Launched **MiME Connect training** for MAC, Support, Billing and other stakeholder teams, establishing it as a recurring capability-building forum.
- Put **Eid-ul-Adha support coverage** in place across MiME Connect and the ERP products, repeating the roster discipline set at Eid-ul-Fitr.
- Invested in team capability — secured **bdNOG21** approval for the DevOps team and rolled out **WireGuard VPN** access for secure remote operations.

---

### June 2026

**Context:** Peak delivery month. ~**447 emails**, ~**1,209 WhatsApp**. Calendar: ERP Closing Stand-Up (26), MiME Health × MiME Go (12), MC training (5), sprint / ticket review.

- Held DevOps through **CCL / CCPLC ERP go-live data migration** (target **1 July**) and the daily **ERP closing stand-ups**.
- On **11 June**, when FIFA World Cup 2026 started, delivered **Football Live Score and Fixture in MiME Go within one day** after COO demand — developed and released the same day.
- Optimized **MiME Live TV** for peak concurrency (highest-thread handling + performance / thread testing).
- Drove **corporate MC data-integrity / clubbing** balance adjustments (approved note sheet + LISP clubbing).
- Shipped **MC Scheduled Release V6.13 (13 June)** and kept live MC issues moving (Nagad pay-bill, IPv6 pools, ISP-partner follow-up).
- Advanced ERP module delivery: **Inventory UAT**, VAT C process, Admin/audit PCN, duplicate DO, negative-stock policy; unblocked the **live automation APK**.
- Set a **mandatory FQDN + HTTPS standard** for all applications (30 June) and handled **CCDL ERP DNS**.
- Kept **MiME Health × MiME Go** moving (integrated project plan, DoctorAchen, CMS) and **Shohoz × MiME API**.
- Unblocked product/release path (Play Store, CCDL / MiME GO APK) while holding the DevOps channel for late-night go-live.

---

### July 2026

**Context:** First month after CCL / CCPLC go-live. ~**495 emails**, ~**1,298 WhatsApp**. Calendar: MiME Health × MiME Go (13), sprint / ticket review / MC training / Product Management.

- Held DevOps through **CCPLC ERP go-live (effective 5 July)** — CCDL ERP maintenance window, CCPLC DNS, SSL/certificate fixes, and post-go-live live issues.
- Migrated **MiME Live** to the **cluster** (with further optimization) to handle peak / World Cup traffic.
- Replaced the paid football-fixture API with **in-house live scrapers** after the vendor API failed to give realtime response.
- Opened the **KTBL engagement** with the first **KTBL-Project Planning** meeting (**9 July**) and stood up the **KTBL ERP pilot** (Purchase, Inventory & Accounting), then started **KTBL live VM** provisioning on the CG network.
- Drove **production hardening**: CCDL/CCPLC system-hardening track, **HA registry servers**, C-Process separate server, ERP ticketing DNS/mail.
- Triaged high-volume **CCDL ERP / infrastructure health alerts** and urgent live defects (negative stock, location, C-Process VAT/delivery).
- Shipped **MC Scheduled Release V6.15 (18 July)** and advanced **MiME Connect Associate App** Play Store / App Store submission.
- Kept **MiME Health × MiME Go** moving (IntelliProve face-scan, WhatsApp integration, MiME Life UI); **CCPLC Sales mobile app** went live.
- Ran July rhythm (sprint, ticket review, MC training, CS ticket review) and sat on the **ERP Implementation Specialist** interview panel.

---

### August 2026 (1–10 Aug, partial month in review window)

**Highlights**
- Continued MiME Health × MiME Go integration forums and Product Management / strategy sprint cadence.  
- Advanced **MiME Connect CR implementation** requests and **DugDugi date-wise deliverables** review/planning.  
- ERP reliability planning: **CCPLC ERP server maintenance window** for performance improvement & HA; purchase/inventory module demonstration follow-through.  
- Investigated financial integrity issues (sales order vs sales invoice amount discrepancy—RCA / DB-change confirmation track) and balance-transfer issues.  

**Outcome framing:** Started H2 with structured CR planning, HA/performance hardening, and financial-data integrity governance.

---

## 2. Leadership Activities

### Team coordination & operating rhythm
- Established and consistently participated in recurring forums that improved alignment across engineering and business:
  - **Stardust Product Management**
  - **Weekly Strategy Sprint**
  - **Support Ticket Review**
  - **MiME Connect training sessions**
  - **ERP Closing Stand-Ups** (esp. June)
- Acted as a cross-thread coordinator for ERP (CCPLC/CCDL/CCL/KTBL), MiME Connect, MiME Go/Health, and DevOps reliability—reducing fragmented ownership across mail and WhatsApp.

### Mentoring & capability building
- Supported DevOps team enablement (VPN/remote access, accounts, conference participation such as bdNOG21, documentation/credentials hygiene via Confluence).  
- Facilitated knowledge transfer through MiME Connect trainings and structured issue walkthroughs in support groups.  
- Contributed to hiring quality via **ERP Implementation Specialist** interview panel participation.

### Process, standards & accountability
- Reinforced change/control practices through PCN/UAT/WCN tracks (Transport Maintenance, Admin/Audit Trail, Inventory UAT, CIPLC WCN approvals).  
- Drove data-integrity accountability (corporate MC clubbing/balance adjustments, duplicate DO controls, negative stock policy confirmation, financial discrepancy RCA).  
- Helped formalize support channels for CCPLC/CCDL ERP and apps, improving escalation clarity for field/business users.

### Cross-departmental collaboration
- Regular collaboration with business, finance/VAT & delivery, sales/distribution, HRIS/HR processes, and partner/vendor threads (e.g. Shohoz partnership, DoctorAchen, Confidence migration requests).  
- Bridged engineering delivery with commercial/AMC and proposal discussions (CPHL/CCDL ERP).

### Conflict / escalation handling
- Owned or co-owned high-severity escalations: server failover/performance, Docker Swarm ingress bottlenecks, live APK failures, portal outages, ERP health alert storms, and urgent field blockers (approvals, login, factory-gate waits).  
- Kept stakeholders informed through dense email/WhatsApp coordination under time pressure.

---

## 3. New Innovations & Improvements

> Refine these with any metrics you have (uptime %, MTTR, release frequency, ticket backlog reduction).

### Product & architecture
- Advanced **MiME Health integration architecture/plan on MiME Go**, translating business milestones into an integrated engineering plan.  
- Supported modular ERP expansion beyond initial go-live (VAT & Delivery, Inventory/Task Management, dashboards phase-3, KTBL purchase/inventory/accounting pilot).  
- Enabled mobile ecosystem readiness (store account access, APK/hotfix coordination, Flutter artifact handling for customer/sales apps).

### Reliability & DevOps
- Strengthened monitoring/alerting awareness and response (CCDL ERP health / infrastructure health alert streams; New Relic onboarding).  
- Drove infrastructure hardening topics: SSL lifecycle, DNS hygiene, HA/performance maintenance windows for CCPLC ERP, VPN/access standardization for DevOps.  
- Addressed platform bottlenecks (Docker Swarm ingress/network constraints; failover/performance on ERP servers).

### Process innovations
- Introduced / reinforced a **multi-forum operating system** (strategy sprint + support ticket review + training + ERP closing stand-ups) that improved visibility and follow-through.  
- Promoted evidence-based support management (dedicated WhatsApp support groups + structured ticket review), improving turnaround visibility for ERP/apps issues.  
- Pushed data-integrity controls as first-class engineering work (clubbing/balance corrections, duplicate DO prevention, order/invoice discrepancy RCA discipline).

### Tools & enablement _(include if accurate)_
- Improved engineering collaboration surfaces (GitHub/Git local repo & VM requests, Confluence DevOps documentation ownership, Jira participation on architecture/backend items).  
- _Optional personal addition:_ AI Chief of Staff / automation for email+WhatsApp triage, meeting prep, and action tracking—if you want this listed as an innovation you introduced/championed.

---

## 4. Skill Sets Developed

### Technical
- **Enterprise ERP delivery lifecycle:** go-live planning, data migration, UAT, hypercare, HA/performance, module rollout (finance/VAT/inventory/sales adjacency).  
- **ISP/OSS product engineering (MiME Connect):** billing schemes, clubbing/integrity, expiry/effective-date ops, IPv6 pools, payment options, CR governance.  
- **Cross-product integration:** MiME Go / MiME Health planning, API partnership discussions, CMS/app update coordination.  
- **DevOps & infrastructure leadership:** certificates, DNS, VPN/access, container/swarm networking issues, monitoring/alerting triage, environment management (dev/UAT/prod).  
- **Mobile release operations:** store access, APK incident response, Flutter delivery coordination.  

### Professional / leadership
- Stakeholder management under high message/meeting load (email + WhatsApp + recurring forums).  
- Escalation management and calm coordination during production incidents.  
- Coaching/enablement of DevOps and support-facing teams; interview participation.  
- Process design: UAT/PCN/WCN discipline, support-ticket operating rhythm, data-integrity RCA culture.  
- Cross-functional communication with business, finance, sales, and partners.

### Working style improvements over 6 months
- From reactive onboarding (Feb) → structured multi-stream ownership (May–Aug).  
- Increased use of recurring ceremonies to prevent silent backlog.  
- Stronger bias toward **documented controls** (approvals, integrity checks, maintenance windows) rather than ad-hoc fixes only.

---

## Suggested quantified add-ons (fill with your numbers)

Use these prompts to make the appraisal more measurable:

1. ERP: go-live date(s), modules live, migration completeness %, major severity-1 incidents and MTTR.  
2. MiME Connect: CR volume closed, integrity issues fixed, training sessions conducted / attendees.  
3. Support: tickets handled / median resolution time for CCPLC/CCDL ERP & Apps groups.  
4. Team: engineers mentored, hiring panels completed, process docs published.  
5. Reliability: alert noise reduced, uptime improvement, maintenance windows executed without prolonged downtime.

---

## Closing statement (template)

Over this review period, I believe I have delivered value as Lead, Software Engineering & DevOps by (1) advancing ERP and MiME platform outcomes under real production pressure, (2) building a clearer operating rhythm for product and support, and (3) strengthening reliability and cross-team accountability. I request feedback on priorities for the next cycle—particularly deeper ownership metrics for ERP HA, MiME Health delivery milestones, and support SLA formalization.

---

## Appendix A — Evidence snapshot (system-derived)

### Communication / work volume (15 Feb – 10 Aug 2026)
- Emails: ~2,068  
- WhatsApp messages: ~3,607 (ingestion denser from Apr/May onward)  
- Tasks tracked in assistant: ~364  

### Recurring leadership forums observed in calendar
- Discussion regarding MiME Health Integration on MiME Go  
- Stardust : Product Management  
- Weekly Strategy Sprint  
- Support Ticket Review – Discussion  
- Training Session – MiME Connect Software  
- ERP Closing Stand-Up | Track & Wrap  

### Major theme clusters in email (illustrative)
- **ERP:** CCDL/CCPLC go-live & migration, VAT & Delivery UAT, Inventory UAT, KTBL pilot, FY budget closing, HA/performance maintenance  
- **MiME:** Connect CRs/integrity/billing, MiME Health × MiME Go, app updates, partnerships  
- **DevOps/Infra:** SSL/DNS/VPN, Docker Swarm, monitoring alerts, environment access  
- **Governance:** Product committee, strategy sprints, support reviews, interview panels  

### Related artifact
- Support ticket reconstruction: `reports/support-tickets-ccplc-ccdl.md`

---

## Appendix B — Your inputs still needed

Please paste or confirm:

1. Exact go-live dates and your personal role (lead / co-lead / reviewer) per ERP wave.  
2. Team size and names of engineers you directly mentored.  
3. Any awards, management appreciation, or KPI scores already shared.  
4. Innovations you want emphasized that are **not** visible in email (architecture decisions, coding standards, CI/CD pipelines, cost savings).  
5. Anything sensitive to **exclude** from the final submission.

Once you provide those raw details, this draft can be tightened into a final manager-ready version with stronger ownership verbs and metrics.
