# Weekly Team Sync — Space × Member × Release (6–10 Sep 2026)

**Meeting:** Weekly Team Review — Software Engineering & DevOps  
**Date:** Thursday, 10 September 2026 (~11:30 AM)  
**Sources:** Sunday Leads Sync minutes + Thursday team sync transcript + live Jira (`CCL`, `DO`, `KTBL`, `CCDL`)  
**Jira pulled:** 2026-09-10T11:20:58 from https://digicontc.atlassian.net  
**Cadence target:** every space runs **weekly fixVersions**; report follows those releases, then shows out-of-release work.

---

## 0. How to read this report

For each **space (project)**:
1. **Release board** — current + upcoming weekly versions and % done
2. **Team member** — (A) tasks on **current** release, (B) **upcoming** releases, (C) **outside** that release (prior version / unversioned) updated this week
3. **Meeting sync** — what leads (Sunday) and team sync (Thursday) said for that space

---

## 1. Week snapshot (all spaces)

| Space | Current weekly release | Date | Progress | Updated this week | Resolved this week | Cadence health |
|-------|------------------------|------|----------|-------------------|--------------------|----------------|
| **CCL** | CCL Release v2.2 | 2026-09-13 | 4/10 (40.0%) | 72 | 17 | OK weekly dates |
| **DO** | MC Release v6.18 | **(no date)** | 1/8 (12.5%) | 12 | 5 | Set weekly releaseDate + tag issues |
| **KTBL** | KTBL_Accounting_Module_Release_V1.1 | 2026-09-09 | 1/1 (100.0%) | 8 | 5 | Mark Released |
| **CCDL** | CCDL Release v1.0 | **(no date)** | 0/0 (0%) | 17 | 7 | Create weekly releases — v1.0 unused |

**Portfolio Done this week:** 34 issues.

### Cross-check — Sunday leads → Thursday close (kept)

| Theme | Sunday leads | Thursday close |
|-------|--------------|----------------|
| CCL drop | Out ~6 PM 10 Sep | **v2.1 Released (5 Sep)**; focus **v2.2 → 13 Sep** |
| Next version lists | Ready before Sunday planning | Partial — CCL v2.2 only **40%**; QA/Issue Found heavy |
| KTBL accounting | Ready 7→8 Sep | **Done**; mark V1.1 Released |
| VAT Statement task | Create | **CCL-3421** on v2.3 (To Do) |
| Notification | QA / 45-day / Sharif | **CCL-3247** on v2.3 QA; target **20 Sep** |
| Dugdugi / Health | Backend-first + WAVE-1 | Health **released 7 Sep**; Dugdugi **today ~3 PM** |
| CCDL migration | — | **15 Sep will slip**; agree date by Sunday |
| Cron / OLT | Cron this month | DO-5264 + OLT on **v6.18**; no releaseDate yet |
| Working practice | Flag ≥60% early | Re-emphasized; Jira = source of truth |

---

## 2. Space: **CCL**

**Current weekly release focus:** `CCL Release v2.2`

### Release boards

| Role | Release | Date | Done/Total | Status mix |
|------|---------|------|------------|------------|
| current | **CCL Release v2.2** | 2026-09-13 | **4/10** (40.0%) | Ready For Deployment 4, Issue Found 3, QA Testing 3 |
| upcoming | **CCL Release v2.3** | 2026-09-20 | **0/6** (0.0%) | To Do 5, QA Testing 1 |
| upcoming | **CCL Release v2.4** | 2026-09-27 | **0/5** (0.0%) | To Do 3, DECISION PENDING 2 |
| upcoming | **CCL Release v2.5** | 2026-10-04 | **0/2** (0.0%) | To Do 2 |

### Current release task list — `CCL Release v2.2`

| Key | Status | Assignee | Summary |
|-----|--------|----------|---------|
| [CCL-3403](https://digicontc.atlassian.net/browse/CCL-3403) | Issue Found | Md Sohanur Rahman | [Vehicle Requisition Summary Report] : This report is not working as expected.  |
| [CCL-3406](https://digicontc.atlassian.net/browse/CCL-3406) | Issue Found | Md Sohanur Rahman | Inventory Move report, Material Ledger Report, Item Register report -> Stock balance mismatch |
| [CCL-3413](https://digicontc.atlassian.net/browse/CCL-3413) | Issue Found | Md Sohanur Rahman | MRR cancel Process/ Vendor Return Adjustment |
| [CCL-3410](https://digicontc.atlassian.net/browse/CCL-3410) | QA Testing | A K M Faisal | [Accounting] : MR Process |
| [CCL-3429](https://digicontc.atlassian.net/browse/CCL-3429) | QA Testing | A K M Faisal | Export Customer related transaction to change in SO and Sales invoice |
| [CCL-3446](https://digicontc.atlassian.net/browse/CCL-3446) | QA Testing | Sharif Rayhan Ahmed | Customer price will be overwritten when applying price adjustment, need discussion |
| [CCL-3347](https://digicontc.atlassian.net/browse/CCL-3347) | Ready For Deployment | A K M Faisal | Report menu option will be a separate menu each and party and brand type filter will be added to all sales report |
| [CCL-3456](https://digicontc.atlassian.net/browse/CCL-3456) | Ready For Deployment | Sharif Rayhan Ahmed | Vehicle Forwarding Is not working for 2nd Forwarding |
| [CCL-3452](https://digicontc.atlassian.net/browse/CCL-3452) | Ready For Deployment | Stein Joachim Rebeiro | [Discount] : Discount should be applied on PSO & SO based on the Ordered Date. |
| [CCL-3453](https://digicontc.atlassian.net/browse/CCL-3453) | Ready For Deployment | Stein Joachim Rebeiro | BAG QTY AND DELIVERED QTY NEED TO FIXED |

### Team member wise (this week)

#### (Unassigned)

_This week:_ **28** updates with no assignee (mostly no fixVersion / backlog). Leads must assign + tag to weekly release.

- [CCL-1354](https://digicontc.atlassian.net/browse/CCL-1354) — **DUPLICATE** — [Weight of Filled Bags Entry] : Malfunction in Packaging Unit and Delivery Point columns in the product lines — _fix: —_ — ↻ updated this week
- [CCL-552](https://digicontc.atlassian.net/browse/CCL-552) — **MISCELLANEOUS** — UAT Feedback [Phase-1] — _fix: —_ — ↻ updated this week
- [CCL-716](https://digicontc.atlassian.net/browse/CCL-716) — **DUPLICATE** — Factory Daily report (Raw materials, Bags and Production vs. Delivery) — _fix: —_ — ↻ updated this week
- [CCL-732](https://digicontc.atlassian.net/browse/CCL-732) — **MISCELLANEOUS** — Discount on Order — _fix: —_ — ↻ updated this week
- [CCL-848](https://digicontc.atlassian.net/browse/CCL-848) — **MISCELLANEOUS** — [Sales Task] : Task of  'Closed' task distribution record is showing in the 'My Task Distribution' tab of users — _fix: —_ — ↻ updated this week
- [CCL-974](https://digicontc.atlassian.net/browse/CCL-974) — **MISCELLANEOUS** — [ Sales Task > Visit Record ] : Wrong / invalid validation error occurs that blocks the creation of ' Sales Visit Record — _fix: —_ — ↻ updated this week
- [CCL-1085](https://digicontc.atlassian.net/browse/CCL-1085) — **MISCELLANEOUS** — [Credit Limit] : Current Outstanding is not getting automatically updated. Moreover, when trying to manually update the  — _fix: —_ — ↻ updated this week
- [CCL-1483](https://digicontc.atlassian.net/browse/CCL-1483) — **MISCELLANEOUS** — [Access Right] : Please remove print button permission for all Manufacturing users in Production Material Issue sub-menu — _fix: —_ — ↻ updated this week
- … +20 more unassigned updates

#### A K M Faisal

_This week:_ resolved **2** · on current release **3** · upcoming releases **1** · prior-release updates **7** · no fixVersion **9**

**A. Current weekly release** (`CCL Release v2.2`)

- [CCL-3410](https://digicontc.atlassian.net/browse/CCL-3410) — **QA Testing** — [Accounting] : MR Process — ○ on release board (no update this week)
- [CCL-3429](https://digicontc.atlassian.net/browse/CCL-3429) — **QA Testing** — Export Customer related transaction to change in SO and Sales invoice — ○ on release board (no update this week)
- [CCL-3347](https://digicontc.atlassian.net/browse/CCL-3347) — **Ready For Deployment** — Report menu option will be a separate menu each and party and brand type filter will be added to all sales report — ✅ resolved this week

**B. Upcoming weekly releases** (later fixVersions)

- [CCL-3247](https://digicontc.atlassian.net/browse/CCL-3247) — **QA Testing** — Sales Notification  — _fix: CCL Release v2.3_ — ○ on release board (no update this week)

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCL-3082](https://digicontc.atlassian.net/browse/CCL-3082) — **Done** — Two new optional fields will to be added in the Customer Creation Form — _fix: CCL Release v2.1_ — ↻ updated this week
- [CCL-3416](https://digicontc.atlassian.net/browse/CCL-3416) — **Done** — Inventory Move -> Depot received Additional bag and Brust bag receive qty should show in report — _fix: CCL Release v2.1_ — ↻ updated this week
- [CCL-3417](https://digicontc.atlassian.net/browse/CCL-3417) — **Done** — Daily cement bag consumption summary report -> Depot transfer additional bag qty should show in report — _fix: CCL Release v2.1_ — ↻ updated this week
- [CCL-3418](https://digicontc.atlassian.net/browse/CCL-3418) — **Done** — Material ledger report -> Indirect raw material + Finish goods +gift item should show in report — _fix: CCL Release v2.1_ — ↻ updated this week
- [CCL-3419](https://digicontc.atlassian.net/browse/CCL-3419) — **Done** — Item Register report-> Finish goods item should show in the report. — _fix: CCL Release v2.1_ — ↻ updated this week
- [CCL-3420](https://digicontc.atlassian.net/browse/CCL-3420) — **Done** — Inventory Balance report->  Finish goods item should show in report — _fix: CCL Release v2.1_ — ↻ updated this week
- [CCL-3451](https://digicontc.atlassian.net/browse/CCL-3451) — **Done** — DO Advice Remarks/web view field - make it read only after approved. — _fix: CCL Release v2.1_ — ✅ resolved this week
- [CCL-1504](https://digicontc.atlassian.net/browse/CCL-1504) — **DECISION PENDING** — MR Advice  — _fix: —_ — ↻ updated this week
- [CCL-2444](https://digicontc.atlassian.net/browse/CCL-2444) — **DECISION PENDING** — [Contact] : Dealer field will be a many to many field instead of many to one field — _fix: —_ — ↻ updated this week
- [CCL-2793](https://digicontc.atlassian.net/browse/CCL-2793) — **DEFERRED** — Retailer target-> Retailer target should not be grater then the delar target — _fix: —_ — ↻ updated this week
- [CCL-3265](https://digicontc.atlassian.net/browse/CCL-3265) — **Done** — CCL General ledger report-> view report throw server error while month between 1/05/2026 to 31/05/2026 — _fix: —_ — ✅ resolved this week
- [CCL-3194](https://digicontc.atlassian.net/browse/CCL-3194) — **In Progress** — Module wise Dashboard Requirements — _fix: —_ — ↻ updated this week
- [CCL-1858](https://digicontc.atlassian.net/browse/CCL-1858) — **Issue Found** — Discount — _fix: —_ — ↻ updated this week
- [CCL-2206](https://digicontc.atlassian.net/browse/CCL-2206) — **QA Testing** — Sales price increase and decrease -> Depot location column missing in the screen — _fix: —_ — ↻ updated this week
- [CCL-3070](https://digicontc.atlassian.net/browse/CCL-3070) — **QA Testing** — collection summary report -> Corporate,export,indivisual,retailer and adjustment value should show in report — _fix: —_ — ↻ updated this week
- [CCL-3214](https://digicontc.atlassian.net/browse/CCL-3214) — **QA Testing** — Depot Dashboard — _fix: —_ — ↻ updated this week

#### Sharif Rayhan Ahmed

_This week:_ resolved **5** · on current release **2** · upcoming releases **2** · prior-release updates **4** · no fixVersion **6**

**A. Current weekly release** (`CCL Release v2.2`)

- [CCL-3446](https://digicontc.atlassian.net/browse/CCL-3446) — **QA Testing** — Customer price will be overwritten when applying price adjustment, need discussion — ○ on release board (no update this week)
- [CCL-3456](https://digicontc.atlassian.net/browse/CCL-3456) — **Ready For Deployment** — Vehicle Forwarding Is not working for 2nd Forwarding — ✅ resolved this week

**B. Upcoming weekly releases** (later fixVersions)

- [CCL-3441](https://digicontc.atlassian.net/browse/CCL-3441) — **DECISION PENDING** — Without amendment sales executives assign with dealer option — _fix: CCL Release v2.4_ — ○ on release board (no update this week)
- [CCL-3444](https://digicontc.atlassian.net/browse/CCL-3444) — **DECISION PENDING** — Executive’s supervisor changing UI needed so that it not need to edit from user creation UI — _fix: CCL Release v2.4_ — ○ on release board (no update this week)

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCL-3411](https://digicontc.atlassian.net/browse/CCL-3411) — **Done** — [Accounting] : Voucher Auto Post — _fix: CCL Release v2.1_ — ✅ resolved this week
- [CCL-3412](https://digicontc.atlassian.net/browse/CCL-3412) — **Done** — Sales Discount option for Bulk sales — _fix: CCL Release v2.1_ — ✅ resolved this week
- [CCL-3414](https://digicontc.atlassian.net/browse/CCL-3414) — **Done** — Effective date is required for VAT declared price. Remove the word NBR from declared price section with a history report — _fix: CCL Release v2.1_ — ✅ resolved this week
- [CCL-3426](https://digicontc.atlassian.net/browse/CCL-3426) — **Done** — Vehicle Allocation: Trip type-Purchase-non mandatory purchase order  — _fix: CCL Release v2.1_ — ✅ resolved this week
- [CCL-1860](https://digicontc.atlassian.net/browse/CCL-1860) — **DECISION PENDING** — Factory Daily Report — _fix: —_ — ↻ updated this week
- [CCL-1895](https://digicontc.atlassian.net/browse/CCL-1895) — **DECISION PENDING** — [Inventory] : New report required named "PR Wise MRR Tracking" — _fix: —_ — ↻ updated this week
- [CCL-1975](https://digicontc.atlassian.net/browse/CCL-1975) — **DECISION PENDING** — [Electric Consumption (PDB)] : Need minor changes in the tree view of Electricity Consumption (PDB) — _fix: —_ — ↻ updated this week
- [CCL-3183](https://digicontc.atlassian.net/browse/CCL-3183) — **DECISION PENDING** — [PR, MR] : When adding items to the PR, if a duplicate validation error occurs, the system does not indicate which item  — _fix: —_ — ↻ updated this week
- [CCL-3184](https://digicontc.atlassian.net/browse/CCL-3184) — **DECISION PENDING** — [PR, MR] : When adding items to the PR & MR, the price and cost related information are being displayed to the user depa — _fix: —_ — ↻ updated this week
- [CCL-3178](https://digicontc.atlassian.net/browse/CCL-3178) — **Ready For Deployment** — [Quotation] : SCM Initiator and SCM HoD roles should get quotation edit permission (maintaining the validations) if the  — _fix: —_ — ✅ resolved this week

#### Stein Joachim Rebeiro

_This week:_ resolved **4** · on current release **2** · upcoming releases **0** · prior-release updates **1** · no fixVersion **9**

**A. Current weekly release** (`CCL Release v2.2`)

- [CCL-3452](https://digicontc.atlassian.net/browse/CCL-3452) — **Ready For Deployment** — [Discount] : Discount should be applied on PSO & SO based on the Ordered Date. — ✅ resolved this week
- [CCL-3453](https://digicontc.atlassian.net/browse/CCL-3453) — **Ready For Deployment** — BAG QTY AND DELIVERED QTY NEED TO FIXED — ✅ resolved this week

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCL-1735](https://digicontc.atlassian.net/browse/CCL-1735) — **Done** — Vehicle wise Product Consumption Information report — _fix: CCL Release v2.1_ — ↻ updated this week
- [CCL-2311](https://digicontc.atlassian.net/browse/CCL-2311) — **DECISION PENDING** — [MIS Report] : MR Initiator is unable to view MIS Reports — _fix: —_ — ↻ updated this week
- [CCL-2089](https://digicontc.atlassian.net/browse/CCL-2089) — **Done** — [System] : Removal of delete button from the system — _fix: —_ — ✅ resolved this week
- [CCL-2614](https://digicontc.atlassian.net/browse/CCL-2614) — **Done** — [MRR] : Challan No. is not showing in the Material Receipt report — _fix: —_ — ✅ resolved this week
- [CCL-2738](https://digicontc.atlassian.net/browse/CCL-2738) — **Done** — Sales Task-> Achievement percentage calculation is incorrect.  — _fix: —_ — ✅ resolved this week
- [CCL-3213](https://digicontc.atlassian.net/browse/CCL-3213) — **Done** — Transport Dashboard — _fix: —_ — ✅ resolved this week
- [CCL-3223](https://digicontc.atlassian.net/browse/CCL-3223) — **QA Testing** — [Access Error] : Access Error for executive role on clicking any record having attachment from the Helpdesk tree view. — _fix: —_ — ↻ updated this week
- [CCL-3405](https://digicontc.atlassian.net/browse/CCL-3405) — **QA Testing** — [Access Error] : On clicking a record from the tree view of Helpdesk > My Tickets that contains an attachment, throws an — _fix: —_ — ↻ updated this week
- [CCL-3067](https://digicontc.atlassian.net/browse/CCL-3067) — **To Do** — [LC Reports] : Wizards need few corrections in the Live Server of CCL & CCDL. — _fix: —_ — ↻ updated this week
- [CCL-3303](https://digicontc.atlassian.net/browse/CCL-3303) — **To Do** — [Quality Control] : After QC is cancelled, there is an amendment button that is not workable. — _fix: —_ — ↻ updated this week

#### Md Sohanur Rahman

_This week:_ resolved **4** · on current release **3** · upcoming releases **6** · prior-release updates **0** · no fixVersion **4**

**A. Current weekly release** (`CCL Release v2.2`)

- [CCL-3403](https://digicontc.atlassian.net/browse/CCL-3403) — **Issue Found** — [Vehicle Requisition Summary Report] : This report is not working as expected.  — ○ on release board (no update this week)
- [CCL-3406](https://digicontc.atlassian.net/browse/CCL-3406) — **Issue Found** — Inventory Move report, Material Ledger Report, Item Register report -> Stock balance mismatch — ↻ updated this week
- [CCL-3413](https://digicontc.atlassian.net/browse/CCL-3413) — **Issue Found** — MRR cancel Process/ Vendor Return Adjustment — ○ on release board (no update this week)

**B. Upcoming weekly releases** (later fixVersions)

- [CCL-3421](https://digicontc.atlassian.net/browse/CCL-3421) — **To Do** — VAT statement: Export Sales need to show separately with zero value in report summary — _fix: CCL Release v2.3_ — ○ on release board (no update this week)
- [CCL-3422](https://digicontc.atlassian.net/browse/CCL-3422) — **To Do** — SPC and PCC CEM II-BM will show sum value together  — _fix: CCL Release v2.3_ — ○ on release board (no update this week)
- [CCL-3423](https://digicontc.atlassian.net/browse/CCL-3423) — **To Do** — Tolerance quantity Receiving — _fix: CCL Release v2.3_ — ○ on release board (no update this week)
- [CCL-3442](https://digicontc.atlassian.net/browse/CCL-3442) — **To Do** — Customer and Retailer Bank Account info tab at Customer, Retailer  Creation UI: — _fix: CCL Release v2.3_ — ○ on release board (no update this week)
- [CCL-3439](https://digicontc.atlassian.net/browse/CCL-3439) — **To Do** — DELIVERY REGISTER report filter Packing Type > Bag & Bulk  — _fix: CCL Release v2.4_ — ○ on release board (no update this week)
- [CCL-3440](https://digicontc.atlassian.net/browse/CCL-3440) — **To Do** — Add Wing-Zone-District  — _fix: CCL Release v2.5_ — ○ on release board (no update this week)

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCL-3197](https://digicontc.atlassian.net/browse/CCL-3197) — **Done** — Daily Invoice wise Delivery Report remove product name from DO NO column and add sales finished good product filter — _fix: —_ — ✅ resolved this week
- [CCL-3363](https://digicontc.atlassian.net/browse/CCL-3363) — **Done** — Column displace issue at voucher list — _fix: —_ — ✅ resolved this week
- [CCL-3365](https://digicontc.atlassian.net/browse/CCL-3365) — **Done** — Voucher operation report format issue and 2nd print button on voucher ui showing error — _fix: —_ — ✅ resolved this week
- [CCL-3366](https://digicontc.atlassian.net/browse/CCL-3366) — **Done** — Accounting user not getting configuration as per access — _fix: —_ — ✅ resolved this week

#### S.M. Mustafizur Rahman

_This week:_ resolved **1** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **1**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCL-3436](https://digicontc.atlassian.net/browse/CCL-3436) — **Done** — LD-2608-23201936  এই  Loading slip  টি Transfer  হচ্ছে না ।  Transfer করার  ব্যাবস্থা করেন। — _fix: —_ — ✅ resolved this week

#### Abdullah

_This week:_ resolved **1** · on current release **0** · upcoming releases **1** · prior-release updates **0** · no fixVersion **1**

**B. Upcoming weekly releases** (later fixVersions)

- [CCL-3424](https://digicontc.atlassian.net/browse/CCL-3424) — **To Do** — "Other Weight" — _fix: CCL Release v2.3_ — ○ on release board (no update this week)

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCL-3251](https://digicontc.atlassian.net/browse/CCL-3251) — **Done** — Need to resolve the identified DO Numbers issue — _fix: —_ — ✅ resolved this week

#### Mustakim Rahman

_This week:_ resolved **0** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **2**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCL-2600](https://digicontc.atlassian.net/browse/CCL-2600) — **DEFERRED** — If i discard a draft bill creation, i can not find the bill creation in PO — _fix: —_ — ↻ updated this week
- [CCL-2602](https://digicontc.atlassian.net/browse/CCL-2602) — **DEFERRED** — Bill creation button will be available if i change the PO number — _fix: —_ — ↻ updated this week

#### Shibly Sohaib

_This week:_ resolved **0** · on current release **0** · upcoming releases **3** · prior-release updates **0** · no fixVersion **0**

**B. Upcoming weekly releases** (later fixVersions)

- [CCL-3427](https://digicontc.atlassian.net/browse/CCL-3427) — **To Do** — New Purchase order format: Local and Foreign Purchase for C process — _fix: CCL Release v2.4_ — ○ on release board (no update this week)
- [CCL-3443](https://digicontc.atlassian.net/browse/CCL-3443) — **To Do** — Combo pack gift items - Process to develop — _fix: CCL Release v2.4_ — ○ on release board (no update this week)
- [CCL-3445](https://digicontc.atlassian.net/browse/CCL-3445) — **To Do** — Fleet report menu assign inventory role name WS Initiator and MI Initiator- — _fix: CCL Release v2.5_ — ○ on release board (no update this week)

### Meeting discussion sync (this space)

**Sunday Leads Sync**

- Sunday: CCL release ~6 PM 10 Sep (staging first); then prepare next weekly version before Sunday planning.
- Sunday: Each lead — Jira release list with start/end dates; incomplete → backlog with reason; flag risk early (≥60%).
- Sunday: VAT Statement task to create; Notification in QA (45-day); Bill Trip / inventory / VAT Delivery on Sharif list.
- Sunday: SO issue → Abdullah after release; KTBL report (Sohan) ready by 7→8 Sep; converter two-way still pending; VAT/NBR decision hanging.

**Thursday Team Sync**

- Thu sync: Next CCL board created ~7 Sep; target release ~13 Sep (Sunday). Expectation: finish by Thursday mindset — gap exists.
- Large items: MRR cancel, Export customer SO→invoice, Customer price overwrite — QA heavy; honesty on scope.
- Sales Notification ~20 Sep; detail-page actions must be QA’d; FE/BE same sprint when possible.
- Sohan: KTBL Excel Done; auto voucher post Done; MRR cancel / vendor return / inventory in QA with feedback.
- Stein: access list follow-up mail today; QA items for this week’s release.
- Process: QA in requirements; Dev-done→QA-start explicit; no last-minute partial release without honesty.

---

## 3. Space: **DO**

**Current weekly release focus:** `MC Release v6.18`

### Release boards

| Role | Release | Date | Done/Total | Status mix |
|------|---------|------|------------|------------|
| current | **MC Release v6.18** | — | **1/8** (12.5%) | Issue Found 1, QA Testing 1, Done 1, To Do 5 |

### Current release task list — `MC Release v6.18`

| Key | Status | Assignee | Summary |
|-----|--------|----------|---------|
| [DO-5477](https://digicontc.atlassian.net/browse/DO-5477) | Done | Mahbub Alum Talukder | If radius/pppoe username contain space,realtime graph is not loading from mikrotik |
| [DO-5566](https://digicontc.atlassian.net/browse/DO-5566) | Issue Found | Saif Ahmed Anik | Implement Bkash, nagad, SSL Commrz PGW - Retry Posted button |
| [DO-5548](https://digicontc.atlassian.net/browse/DO-5548) | QA Testing | Saif Ahmed Anik | Dynamic OLT,ONU realtime data mapping throughout the system instead of old dammy models |
| [DO-5359](https://digicontc.atlassian.net/browse/DO-5359) | To Do | Hasin Arman | [MC & Associate_Portal]: Client Router login Option from User Profile from Associate Portal and MC system |
| [DO-5264](https://digicontc.atlassian.net/browse/DO-5264) | To Do | Mahbub Alum Talukder | Cron Job optimization/streamlining  issue. |
| [DO-5561](https://digicontc.atlassian.net/browse/DO-5561) | To Do | Mahbub Alum Talukder | [MAC Based] Emergency Balance for 3 days / Grace Period Option for Individual Clients (Expired ) from Admin Portal |
| [DO-5542](https://digicontc.atlassian.net/browse/DO-5542) | To Do | Saif Ahmed Anik | Download  of customer data, including NAS, POP, PON, and ONU Interface information | FTTX |
| [DO-5550](https://digicontc.atlassian.net/browse/DO-5550) | To Do | Saif Ahmed Anik | Convert all count data (number) into metrics decemal values in MC dashboard |

### Team member wise (this week)

#### ABM Shihab Uddin

_This week:_ resolved **5** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **5**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [DO-5549](https://digicontc.atlassian.net/browse/DO-5549) — **Done** — Fix company name on all email — _fix: —_ — ✅ resolved this week
- [DO-5519](https://digicontc.atlassian.net/browse/DO-5519) — **READY FOR DEPLOYMENT** — [Associate_Portal]: Need to add date range filter for Payment Undo Log. — _fix: —_ — ✅ resolved this week
- [DO-5556](https://digicontc.atlassian.net/browse/DO-5556) — **READY FOR DEPLOYMENT** — Corporate customers service line needs to be updated at the end of the month — _fix: —_ — ✅ resolved this week
- [DO-5557](https://digicontc.atlassian.net/browse/DO-5557) — **READY FOR DEPLOYMENT** — Balance check should be removed during bulk recharge preview. — _fix: —_ — ✅ resolved this week
- [DO-5559](https://digicontc.atlassian.net/browse/DO-5559) — **READY FOR DEPLOYMENT** — FTTX Observations — _fix: —_ — ✅ resolved this week

#### Saif Ahmed Anik

_This week:_ resolved **0** · on current release **4** · upcoming releases **0** · prior-release updates **0** · no fixVersion **1**

**A. Current weekly release** (`MC Release v6.18`)

- [DO-5566](https://digicontc.atlassian.net/browse/DO-5566) — **Issue Found** — Implement Bkash, nagad, SSL Commrz PGW - Retry Posted button — ↻ updated this week
- [DO-5548](https://digicontc.atlassian.net/browse/DO-5548) — **QA Testing** — Dynamic OLT,ONU realtime data mapping throughout the system instead of old dammy models — ○ on release board (no update this week)
- [DO-5542](https://digicontc.atlassian.net/browse/DO-5542) — **To Do** — Download  of customer data, including NAS, POP, PON, and ONU Interface information | FTTX — ↻ updated this week
- [DO-5550](https://digicontc.atlassian.net/browse/DO-5550) — **To Do** — Convert all count data (number) into metrics decemal values in MC dashboard — ○ on release board (no update this week)

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [DO-5565](https://digicontc.atlassian.net/browse/DO-5565) — **To Do** — There must be a log in Services tab about bundle billable active/inactive. — _fix: —_ — ↻ updated this week

#### Mahbub Alum Talukder

_This week:_ resolved **0** · on current release **3** · upcoming releases **0** · prior-release updates **0** · no fixVersion **0**

**A. Current weekly release** (`MC Release v6.18`)

- [DO-5477](https://digicontc.atlassian.net/browse/DO-5477) — **Done** — If radius/pppoe username contain space,realtime graph is not loading from mikrotik — ✅ resolved this week
- [DO-5264](https://digicontc.atlassian.net/browse/DO-5264) — **To Do** — Cron Job optimization/streamlining  issue. — ↻ updated this week
- [DO-5561](https://digicontc.atlassian.net/browse/DO-5561) — **To Do** — [MAC Based] Emergency Balance for 3 days / Grace Period Option for Individual Clients (Expired ) from Admin Portal — ○ on release board (no update this week)

#### Md Zahid Hassan

_This week:_ resolved **0** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **2**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [DO-5563](https://digicontc.atlassian.net/browse/DO-5563) — **To Do** — [Test Case][MAC Based] Emergency Balance for 3 days / Grace Period Option for Individual Clients (Expired ) from Admin P — _fix: —_ — ↻ updated this week
- [DO-5564](https://digicontc.atlassian.net/browse/DO-5564) — **To Do** — [Test Case] Cron Job optimization/streamlining  issue. — _fix: —_ — ↻ updated this week

#### Hasin Arman

_This week:_ resolved **0** · on current release **1** · upcoming releases **0** · prior-release updates **0** · no fixVersion **1**

**A. Current weekly release** (`MC Release v6.18`)

- [DO-5359](https://digicontc.atlassian.net/browse/DO-5359) — **To Do** — [MC & Associate_Portal]: Client Router login Option from User Profile from Associate Portal and MC system — ○ on release board (no update this week)

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [DO-5546](https://digicontc.atlassian.net/browse/DO-5546) — **To Do** — Summary simple & consolidated report for associate portal. — _fix: —_ — ↻ updated this week

### Meeting discussion sync (this space)

**Sunday Leads Sync**

- Sunday: Cron permanent fix this month (DO-5264 class); MC time management already escalated by Sohel.

**Thursday Team Sync**

- Thu sync (Mahbub): Dynamic OLT/ONU — sync largely done, full-system connect ~18 points, cannot blind-promise.
- MC path ~14 Sep testing → ~20 Sep release; Saif metrics decimal today; Shihab OLT sync test cases; Arman report → QA Sunday.
- Cron ~1 week displaces other MC work; MAC emergency balance priority toward Saturday testing.
- Push approval delay → file as issue; early risk flagging reinforced hard.

---

## 4. Space: **KTBL**

**Current weekly release focus:** `KTBL_Accounting_Module_Release_V1.1`

### Release boards

| Role | Release | Date | Done/Total | Status mix |
|------|---------|------|------------|------------|
| current | **KTBL_Accounting_Module_Release_V1.1** | 2026-09-09 | **1/1** (100.0%) | Done 1 |

### Current release task list — `KTBL_Accounting_Module_Release_V1.1`

| Key | Status | Assignee | Summary |
|-----|--------|----------|---------|
| [KTBL-12](https://digicontc.atlassian.net/browse/KTBL-12) | Done | Mustakim Rahman | Voucher List Export Report |

### Team member wise (this week)

#### Stein Joachim Rebeiro

_This week:_ resolved **3** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **3**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [KTBL-15](https://digicontc.atlassian.net/browse/KTBL-15) — **Done** — [VHD Portal] : Manual Test Findings -v_01 — _fix: —_ — ✅ resolved this week
- [KTBL-16](https://digicontc.atlassian.net/browse/KTBL-16) — **Done** — [VHD Portal] : In draft state, editing the Bill from Purchase Orders instead of VHD Portal, does not update the bill amo — _fix: —_ — ✅ resolved this week
- [KTBL-17](https://digicontc.atlassian.net/browse/KTBL-17) — **Done** — Posted by and Post action date value not showing — _fix: —_ — ✅ resolved this week

#### Mustakim Rahman

_This week:_ resolved **2** · on current release **1** · upcoming releases **0** · prior-release updates **0** · no fixVersion **2**

**A. Current weekly release** (`KTBL_Accounting_Module_Release_V1.1`)

- [KTBL-12](https://digicontc.atlassian.net/browse/KTBL-12) — **Done** — Voucher List Export Report — ✅ resolved this week

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [KTBL-19](https://digicontc.atlassian.net/browse/KTBL-19) — **Done** — there is no draft item but system showing draft voucher — _fix: —_ — ✅ resolved this week
- [KTBL-4](https://digicontc.atlassian.net/browse/KTBL-4) — **QA Testing** — Accounting Module Preparation for Pilot — _fix: —_ — ↻ updated this week

#### (Unassigned)

_This week:_ **1** updates with no assignee (mostly no fixVersion / backlog). Leads must assign + tag to weekly release.

- [KTBL-18](https://digicontc.atlassian.net/browse/KTBL-18) — **To Do** — Collection column should show proper value — _fix: —_ — ↻ updated this week

#### Abdullah

_This week:_ resolved **0** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **1**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [KTBL-3](https://digicontc.atlassian.net/browse/KTBL-3) — **Issue Found** — [Purchase Bill] : Bill amount is showing 0 regardless of the PO price. — _fix: —_ — ↻ updated this week

### Meeting discussion sync (this space)

**Sunday Leads Sync**

- Sunday: KTBL Accounting Report (Sohan) ready by 7 Sep, hand over by 8 Sep; empty cells auto-populate; converter two-way pending.

**Thursday Team Sync**

- Thu sync: Sohan confirmed KTBL Excel Done; Mustakim — dummy report released; next week O&M BRS sign-off; KTBL meeting today.

---

## 5. Space: **CCDL**

**Current weekly release focus:** `CCDL Release v1.0`

### Release boards

| Role | Release | Date | Done/Total | Status mix |
|------|---------|------|------------|------------|
| current | **CCDL Release v1.0** | — | **0/0** (0%) | — |

### Team member wise (this week)

#### Mustakim Rahman

_This week:_ resolved **6** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **7**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCDL-548](https://digicontc.atlassian.net/browse/CCDL-548) — **Done** — Documentation list Config need to move to sales configuration  — _fix: —_ — ✅ resolved this week
- [CCDL-550](https://digicontc.atlassian.net/browse/CCDL-550) — **Done** — Customer can not be send to Legal before Approval — _fix: —_ — ✅ resolved this week
- [CCDL-587](https://digicontc.atlassian.net/browse/CCDL-587) — **Done** — Daily sales statement report is not showing data — _fix: —_ — ✅ resolved this week
- [CCDL-590](https://digicontc.atlassian.net/browse/CCDL-590) — **Done** — Raw Material wise multiple location selection option for Daily Production Entry  — _fix: —_ — ✅ resolved this week
- [CCDL-600](https://digicontc.atlassian.net/browse/CCDL-600) — **Done** — [Reporting] In Accounting module, General Ledger Report is currently not displaying properly. — _fix: —_ — ✅ resolved this week
- [CCDL-604](https://digicontc.atlassian.net/browse/CCDL-604) — **Done** — GL Report View  — _fix: —_ — ✅ resolved this week
- [CCDL-510](https://digicontc.atlassian.net/browse/CCDL-510) — **Review** — List of CCDL observation & CR — _fix: —_ — ↻ updated this week

#### S.M. Mustafizur Rahman

_This week:_ resolved **0** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **4**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCDL-579](https://digicontc.atlassian.net/browse/CCDL-579) — **Review** — [Sales Customer Wise Credit Limit Report]  Add filter column party name — _fix: —_ — ↻ updated this week
- [CCDL-580](https://digicontc.atlassian.net/browse/CCDL-580) — **Review** — [Inventory balance report ]   Location multipul selection required — _fix: —_ — ↻ updated this week
- [CCDL-581](https://digicontc.atlassian.net/browse/CCDL-581) — **Review** — [District average report]   — _fix: —_ — ↻ updated this week
- [CCDL-582](https://digicontc.atlassian.net/browse/CCDL-582) — **Review** — [Delivery register (region wise summary )]    Sales executive list only visible sales and marketing department. — _fix: —_ — ↻ updated this week

#### Stein Joachim Rebeiro

_This week:_ resolved **1** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **2**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCDL-566](https://digicontc.atlassian.net/browse/CCDL-566) — **Done** — [Sales Task] : Selected Executive and then region wise Dealer should load in the Sales Task (i.e. Collection Task). — _fix: —_ — ✅ resolved this week
- [CCDL-571](https://digicontc.atlassian.net/browse/CCDL-571) — **QA Testing** — [Access Right] : Transport Initiator and Transport HoD should get fleet menu permission to create, edit and view records — _fix: —_ — ↻ updated this week

#### (Unassigned)

_This week:_ **3** updates with no assignee (mostly no fixVersion / backlog). Leads must assign + tag to weekly release.

- [CCDL-444](https://digicontc.atlassian.net/browse/CCDL-444) — **Won't Do** — [Products] : All products have been stored as Raw Materials in the system. — _fix: —_ — ↻ updated this week
- [CCDL-465](https://digicontc.atlassian.net/browse/CCDL-465) — **Won't Do** — [Report] : The logo is not properly positioned in the reports — _fix: —_ — ↻ updated this week
- [CCDL-596](https://digicontc.atlassian.net/browse/CCDL-596) — **Miscellaneous** — [Customer] : According to client, sales admin should get customer approve button permission. — _fix: —_ — ↻ updated this week

#### Mim Jannat Talukder

_This week:_ resolved **0** · on current release **0** · upcoming releases **0** · prior-release updates **0** · no fixVersion **1**

**C. Outside current weekly release** (prior release close-out, other version, or **no fixVersion**) — updates this week

- [CCDL-530](https://digicontc.atlassian.net/browse/CCDL-530) — **Won't Do** — [Products] : While creating a service product for Landed Cost, the Invoicing Policy field in the Product Master is not s — _fix: —_ — ↻ updated this week

### Meeting discussion sync (this space)

**Sunday Leads Sync**

- Sunday: CCDL Bill Trip report flagged (Sharif); Notification/Offline on mobile; backend↔app changes must be flagged.

**Thursday Team Sync**

- Thu sync: CCDL migration 15 Sep will slip — tentative date with Sohel/ERP by Sunday; Dugdugi migration today PM; test cluster under-resourced.
- Dugdugi release today ~3 PM; Health WAVE-1 released Mon 7 Sep; Monir — Sohel handover mail today; Firebase next week.
- Mustakim: voting/PCN last week; unplanned App Store mail prep (resolved).

---

## 6. Cross-cutting decisions & process (from both meetings)

1. **Weekly releases are mandatory per space** — CCL is the template (v2.2 → v2.3 → v2.4…). DO must set **releaseDate on v6.18**; CCDL must create real weekly versions and tag work; KTBL must **mark V1.1 Released**.
2. **Sunday = plan** (dated Jira lists per person); **Thursday = status**. Incomplete → backlog **with why**.
3. Flag delay early if ≥60% likelihood — soft warning today, harder next time.
4. Requirement meetings need organizer + chair + notes; **QA must join**; Dev-done → QA-start must be explicit.
5. **Honesty over partial surprise releases** — especially CCL v2.2 if Issue Found / QA incomplete.
6. All company work in Jira with **fixVersion**; no hidden tasks.
7. CCDL migration date change → pre-align Sohel/ERP **by Sunday**; Dugdugi migration/release today PM.
8. VAT/NBR strategic decision still hanging — meeting with Sohel after CCL crunch.

## 7. Open actions (carry to Sunday 14 Sep)

| # | Action | Owner | Due |
|---|--------|--------|-----|
| 1 | CCL **v2.2**: honest ship list for **13 Sep** | Faisal + Sharif + QA | Before Sunday |
| 2 | Keep v2.3 Notification + VAT Statement moving | Faisal / Sohan / Sharif | Ongoing |
| 3 | DO: set **weekly releaseDate on MC v6.18**; tag unversioned Done/Ready | Mahbub | Before Sunday |
| 4 | DO: OLT revised date; cron vs capacity with Faiz | Mahbub + Faiz | This week |
| 5 | Emergency balance (MAC) — Saturday testing path | Zahid / Mahbub | Sat 12 Sep |
| 6 | KTBL: mark **Accounting V1.1 Released**; triage overdue | Mustakim / Stein | Fri–Sun |
| 7 | CCDL: create **weekly** releases; assign open + migration to fixVersion | Sharif / CCDL lead | Before Sunday |
| 8 | CCDL migration tentative new date → Sohel/ERP | Mahbub + Faiz | Sunday |
| 9 | Dugdugi release 3 PM + migration PM | Faisal / Mahbub / Abdullah | Today |
| 10 | Notification detail-page QA (CCL-3247) | Faisal / Fuad | Before 20 Sep |
| 11 | Stein access-control follow-up mail | Stein | Today |
| 12 | Monir — Sohel handover mail; Firebase next week | Monir | Today / next week |
| 13 | Arman summary report → QA | Arman / Mahbub | Sunday |
| 14 | Every lead: next-week release list with **start/end per person** | All leads | Before Sunday |
| 15 | Save these minutes in Calendar → Team Review 10 Sep | Faiz | Today |

## 8. One-line close

**CCL** weekly cadence works but **v2.2 ~40%** for 13 Sep — be honest. **DO v6.18** undated with much **unversioned** work. **KTBL V1.1** Done — flip Released. **CCDL** active but weekly release unused. Meeting commitments (Health, Dugdugi, migration slip, OLT/cron, process) stay in force.

---

*Raw Jira extract: `reports/_jira-week-by-space-member.json`. Paste into Calendar → Weekly Team Review (10 Sep) → Minutes.*
