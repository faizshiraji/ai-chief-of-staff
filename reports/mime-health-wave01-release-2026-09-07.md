# MiME Health — WAVE01 Release Pack  
**Release date:** 7 September 2026  
**Product:** MiME Health (on MiME Go)  
**Prepared by:** DevOps / Software Engineering — Faiz Shiraji  
**Audience:** Product Committee, Leadership, Pilot stakeholders  
**Scope source:** WAVE01 Features In Scope (delivery checklist)

---

## A) Email draft — release announcement

**To:** Product Management Committee distribution (Tausif Ahmed, Khalid Islam, Mahmood Ulhaq, Ahmed Anwar Hasan, Md. Sohel, Faruque Hossain, and relevant leads)  
**Cc:** DevOps / MiME Health delivery team (Faisal, Yousuf, Ataur, and as applicable)  
**Subject:** MiME Health WAVE01 — Beta Internal Release for Pilot | 7 September 2026

---

Dear all,

Based on our last approved product development plan, we are pleased to confirm that **MiME Health WAVE-1** has been released on **7 September 2026** and is now ready to commence the **pilot phase**.

Please note that this is a **beta internal release** for controlled pilot use only — not a full public / GA release. Detailed **release notes are attached**. And the app APK versions are shared in the below link —

**[Insert APK download / Drive link here]**

For this version, some **UI changes were also applied on demand** based on recent feedback and are reflected in the attached release notes.

### Included in WAVE01
- MiME Health core integration on MiME Go  
- IntelliProve face-scan and biomarker / metrics flow  
- Result display and PDF-oriented reporting path  
- UAT track and pilot readiness (testing + rollout)  
- On-demand UI refinements included in this beta build  

### Deferred
- **Family profile** → Wave 3 (**17 October 2026**)  
- Full Bengali localization (in progress)  
- Final standardized Hypertension report template (assessment with IntelliProve ongoing)  

### Pilot next steps
1. Run WAVE01 pilot on the agreed user/environment set  
2. Collect functional / UX / UAT feedback  
3. Continue IntelliProve follow-ups (BP specialist review + Cardiac Insights)  
4. Confirm BP monitor + oximeter availability for testing  
5. Feed pilot findings into Wave 2 / Wave 3 backlog  

Please treat this as **beta / pilot-ready**, not full public GA. Kindly review the **attached release notes** for the full feature list, known items, and UI changes in this version.

Regards,  
**Faiz Shiraji**  
Lead, Software Engineering & DevOps  
Stardust Telecom Ltd.

---

## B) Release notes — MiME Health WAVE01

### Document control
| Field | Value |
|--------|--------|
| Product | MiME Health (MiME Go) |
| Release | **WAVE01** |
| Version label | WAVE01 / 2026-09-07 |
| Release type | **Beta internal / pilot release** |
| Release date | 7 September 2026 |
| Decision basis | Product Management Committee — 30 August 2026 |
| Scope basis | WAVE01 **Features In Scope** checklist |

### 1. Overview
WAVE01 enables secure signup/profile setup, face enrollment with liveness, IntelliProve face-scan vitals on Android and iOS, and a bilingual (English + Bangla) results dashboard — sufficient to start a controlled **pilot**.

### 2. Features included (in scope)

#### 2.1 Authentication & profile
| Feature | Detail |
|---------|--------|
| Sign-in | Email / Phone (OTP) + Google / Apple |
| Medical profile | One-time: DOB, sex, height, weight, existing conditions, medications |
| Consent | ToS, Privacy, IntelliProve health-data consent |
| Localization | English + Bangla |

#### 2.2 Security & identity verification
| Feature | Detail |
|---------|--------|
| Registration face scan | Google ML Kit + liveness (anti-spoof) |
| Enrollment | Face bound to verified account; selfie ↔ face match |
| Verification | Identity confirmation layer; OTP fallback |
| Storage & audit | Encrypted face-template only (no raw image); verification audit log |

#### 2.3 IntelliProve integration & scanning
| Feature | Detail |
|---------|--------|
| SDK | IntelliProve on **Android + iOS** |
| Pre-scan | Lighting, framing, distance, motion checks |
| Scan | 20–30 second capture |
| Persistence | Results per profile with timestamps + device ID |
| History | Scan history list and detail view |

#### 2.4 Data display & dashboard
| Feature | Detail |
|---------|--------|
| Results | **6 biomarkers + 6 metrics** with ranges, bands, definitions (EN + Bangla) |
| Compliance | Mandatory IntelliProve **no-medical-advice** disclaimer (always visible) |
| Home | Basic dashboard — latest scan + quick-scan CTA |

### 3. Out of scope (WAVE01)
| Item | Target |
|------|--------|
| Family profile | **Wave 3** — 17 October 2026 |
| Standardized Hypertension add-on report template | Under assessment with IntelliProve |
| Full GA / unrestricted public rollout | After successful pilot |

### 4. Dependencies & partners
- **IntelliProve** — SDK, biomarkers/metrics, disclaimer requirements, BP/Cardiac specialist feedback  
- **Google ML Kit** — registration face scan + liveness  
- **MiME Go** — host app / platform  
- **COO office** — digital BP monitor + oximeter for validation testing  

### 5. Known items / watchlist
| Item | Note | Owner track |
|------|------|-------------|
| BP scan accuracy vs manual reference | Dataset shared; IntelliProve BP team reviewing (Lara, 3 Sep) | DevOps ↔ IntelliProve |
| Cardiac Insights / mobile scanning parity | Vendor answers received (3 Sep); close remaining gaps | DevOps / Product |
| Hypertension report format | Obtain IntelliProve format; propose standard template for Mime Health | Faiz / DevOps |
| Pilot hardware | Confirm BP monitor + oximeter availability | COO / Pilot lead |
| Bangla terminology polish | EN+BN in scope; keep user-friendly clinical wording (avoid raw MT-only copy) | Product + DevOps |

### 6. Pilot guidance
- Use **agreed pilot accounts only**  
- Log defects with: platform (Android/iOS), steps, lighting/scan conditions, scan ID / timestamp, screenshot, expected vs actual  
- Confirm disclaimer visibility and consent flows in every pilot session  
- Do not announce full public availability until Product Committee clears GA  

### 7. Rollback / support
- Rollback decision: Product + DevOps lead  
- Technical support: MiME Health delivery squad (DevOps)  
- Vendor escalations: IntelliProve account contact (Lara De Clerck / as designated)  

### 8. Upcoming waves (reference)
| Wave | Focus | Target |
|------|--------|--------|
| **WAVE01** | Auth, face verify, IntelliProve scan, EN/BN dashboard — **pilot** | **7 Sep 2026** ← this release |
| Wave 3 | Family profile | 17 Oct 2026 |
| Post-pilot | Hypertension template standardization, GA readiness | TBD from pilot |

### 9. Approval / distribution
| Role | Name | Action |
|------|------|--------|
| Engineering & DevOps | Faiz Shiraji | Release owner |
| Product | Tausif Ahmed / Product Committee | Pilot oversight |
| Delivery | Faisal / Yousuf / Ataur (as assigned) | Build, UAT, ops support |

---

*Draft updated from WAVE01 Features In Scope screenshot — adjust distribution list, exact build/version number, pilot user list, and on-call roster before sending.*
