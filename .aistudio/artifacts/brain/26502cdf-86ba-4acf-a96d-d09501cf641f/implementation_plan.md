# Parvez Refrigeration — Service Price Update Plan

Update all refrigerator repair service charges and the technician inspection fee across the bilingual (**বাংলা** & **English**) catalog, booking estimator, and confirmation summaries while keeping the existing Google Maps and Firebase booking flow intact.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> **Confirm Proposed New Service Prices Before Applying**
> You selected updating **all services** and skipped specifying custom amounts. Below is the proposed competitive **Dhaka home-service pricing schedule (BDT)** for every service and the inspection fee.
> - **Tap Proceed** if you want to apply these exact updated prices immediately.
> - **Tap Revise (or reply with your numbers)** if you want different minimum/maximum `৳` amounts for any specific service or inspection fee.

| Service (বাংলা / English) | Current Charge | Proposed New Charge |
| :--- | :---: | :---: |
| **ফ্রিজ ঠাণ্ডা না হওয়া সমাধান** / Cooling Issue Diagnosis & Fix | ৳500 – ৳1,200 | **৳400 – ৳1,000** |
| **ফ্রিজের গ্যাস রিফিল ও লিক চেক** / Refrigerant Gas Refill | ৳1,500 – ৳2,600 | **৳1,200 – ৳2,200** |
| **কম্প্রেসার ও রিলে-ওভারলোড মেরামত** / Compressor & Relay Repair | ৳900 – ৳4,500 | **৳800 – ৳4,000** |
| **থার্মোস্ট্যাট, সেন্সর ও সার্কিট রিপেয়ার** / Thermostat, Sensor & PCB | ৳800 – ৳2,400 | **৳700 – ৳2,000** |
| **ড্রেইন ব্লক ও পানি পড়া সমাধান** / Drain Block & Water Leakage | ৳450 – ৳900 | **৳350 – ৳800** |
| **ডোর রাবার (গ্যাসকেট) পরিবর্তন** / Door Gasket & Seal Replacement | ৳700 – ৳1,600 | **৳600 – ৳1,400** |
| **সম্পূর্ণ ফ্রিজ ও কয়েল ক্লিনিং সার্ভিসিং** / Full Deep Fridge Servicing | ৳600 – ৳1,100 | **৳500 – ৳1,000** |
| **টেকনিশিয়ান পরিদর্শন ফি** / Technician Inspection Fee *(waived if repaired)* | ৳300 | **৳200** |

---

## 1. Overview & Core Concept

- **What It Does**: Refreshes all 7 refrigerator repair service price ranges and the inspection visit fee across the home service catalog, multi-select sticky bottom bar, 3-step booking summary, and newly submitted Firestore bookings.
- **Target Audience / Persona**: Customers of **Parvez Refrigeration (পারভেজ রেফ্রিজারেশন)** comparing repair costs in Bengali or English before confirming a doorstep visit.
- **Key Value**: Centralizes both service ranges and the inspection fee into a single source of truth so future price adjustments automatically propagate to every bilingual label and booking calculation.

---

## 2. User Experience & Visual Design

- **Key User Flows Affected**:
  1. **Home Services Catalog**: Each service card displays its updated `৳` estimated range badge, and selecting one or more services dynamically recalculates the floating bottom bar's combined `৳ min – ৳ max` estimate.
  2. **Booking Step 1 & Step 3 Summary**: Service checkboxes and the final estimate breakdown reflect the updated service charges and updated `৳200` inspection fee policy (completely waived when repaired) in both **বাংলা** and **English**.
  3. **Bookings & Tracking Cards**: New bookings record the updated `estimatedMinBdt` and `estimatedMaxBdt` values in Cloud Firestore, while previously submitted bookings retain their original historical snapshot totals.
- **Visual Identity & Typography**:
  - Preserves the existing **Frost Cobalt / Glacier Teal / Mascot Crimson** Material 3 palette and **Hind Siliguri + Plus Jakarta Sans** typography.
  - Enhances price badge formatting so if a service's minimum and maximum charges are ever equal (fixed price), the UI renders a clean single amount (`৳500`) instead of a redundant range (`৳500–৳500`).

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Single Source of Truth for Inspection Fee Copy**
  - *Chosen Approach*: Inject the numeric inspection fee constant directly into the bilingual string formatter instead of keeping hardcoded `৩০০৳` / `৳300` text inside the localization dictionary.
  - *Why*: Eliminates drift between the catalog pricing configuration and the booking confirmation policy card across both languages.
  - *Alternatives Considered*: Editing hardcoded strings manually — rejected because future fee edits could leave stale numbers in one language.

- **Decision 2 — Preserve Historical Booking Estimates in Firestore**
  - *Chosen Approach*: Keep existing booked documents unchanged in Cloud Firestore; apply updated prices to the catalog and all new bookings going forward.
  - *Why*: Customers who already booked under an earlier price range should never see their active or completed booking estimate silently altered.
  - *Alternatives Considered*: Retroactively mutating past bookings — rejected to protect customer trust and audit consistency.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Pricing Data Flow

```
┌──────────────────────────────────────────────────────────┐
│          Centralized Bilingual Service Catalog           │
│  • 7 Service Items (estimatedMinBdt, estimatedMaxBdt)    │
│  • Inspection Fee Constant (INSPECTION_FEE_BDT = 200)    │
└────────────┬─────────────────────────────┬───────────────┘
             │                             │
             ▼                             ▼
┌─────────────────────────┐   ┌────────────────────────────┐
│  Bilingual Formatter    │   │   UI & Booking Estimator   │
│  • Dynamic fee notice   │   │   • Home Service Cards     │
│  • Single vs Range ৳    │   │   • Sticky Selection Bar   │
│    price formatting     │   │   • Step 3 Confirm Card    │
└─────────────────────────┘   └─────────────┬──────────────┘
                                            │
                                            ▼
                              ┌────────────────────────────┐
                              │  BookingRepository ->      │
                              │  Cloud Firestore Snapshot  │
                              └────────────────────────────┘
```

### Data Model & Interactive State Mapping

- **Catalog State**: `ServiceCatalogItem` entries carry updated `estimatedMinBdt` / `estimatedMaxBdt` values (`Long`) within Firestore security rule bounds (`0..100000`).
- **Price Formatting Helper**: Formats `৳min` when `min == max`, or `৳min–৳max` when `max > min`, across service cards, sticky action bar, and Step 3 confirmation summary.
- **Booking Submission**: `BookingRepository.createBooking(...)` sums the updated min/max estimates of selected services and writes them to `/users/{userId}/bookings/{bookingId}` without requiring any schema or security rule changes.
