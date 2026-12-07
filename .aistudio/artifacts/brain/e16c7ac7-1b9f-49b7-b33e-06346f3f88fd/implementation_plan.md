# Service Provider & Technician Dispatch Portal

Add a role-aware Service Provider (Technician) authentication flow and dedicated dispatch workspace inside **Fridge Repair Service**, enabling Parvez Refrigeration technicians to review incoming bookings, update service stages in one tap, and launch turn-by-turn **Google Maps** navigation to confirmed customer locations.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The following product and workflow decisions were confirmed during clarification and establish the design baseline for implementation:

- **Confirmed Decision 1 — Login Entry**: Add a role selector (`গ্রাহক / Customer` vs. `সার্ভিস প্রোভাইডার / Technician`) directly on the login screen supporting both **Authorized Provider Google Sign-In** and **Technician Phone/Email + PIN**.
- **Confirmed Decision 2 — Dashboard Structure**: Organize technician orders across three tabs: **অপেক্ষমান (Pending)**, **চলমান (Active)**, and **সম্পন্ন (Completed)**.
- **Confirmed Decision 3 — Status & Navigation Controls**: Provide one-tap booking status updates across every lifecycle stage alongside an **Open in Google Maps** navigation button once a booking is confirmed.
- **Recommended Default — Initial Technician PIN & Allowlist**: Pre-configure the authorized provider identity using the workshop profile (`parvezhj1@gmail.com` and primary shop phone `01754359069`) with a changeable 6-digit Technician PIN initialized on first setup so the provider can sign in immediately without manual database seeding, and manage/update the PIN later from the Provider Profile tab.

---

## 1. Overview & Core Concept

- **What It Does**: Transforms the app into a unified dual-role platform sharing one bilingual (**বাংলা / EN**) codebase and data store. Customers continue booking fridge repairs and tracking technicians, while Service Providers log into a dedicated Operations Shell to accept requests, advance repair statuses (`Pending → Confirmed → On The Way → In Progress → Completed`), inspect customer home addresses alongside pinned GPS coordinates, and navigate directly via Google Maps.
- **Target Audience / Persona**: Parvez Hossain and workshop technicians responding to doorstep refrigeration repair requests across Dhaka and nearby zones, often on the move.
- **Key Value**: Eliminates manual WhatsApp-only status coordination by putting real-time order confirmation, live status progression, customer call/WhatsApp shortcuts, digital invoices, and one-tap Google Maps routing inside the app itself.

---

## 2. User Experience & Visual Design

### Key User Flows

1. **Role-Aware Login Flow**:
   - After tapping **"এগিয়ে যান"** on the welcome intro screen, the user sees the login card with a sleek two-segment pill toggle at the top: **গ্রাহক (Customer)** and **সার্ভিস প্রোভাইডার (Technician)**.
   - Selecting **Technician** switches the card subtitle and fields to Technician credentials (**ইমেইল বা মোবাইল নম্বর** + **টেকনিশিয়ান পিন**), with a **"মনে রাখুন"** checkbox and **"Google দিয়ে প্রোভাইডার লগইন"** option for authorized cloud access (`parvezhj1@gmail.com`).
   - Invalid or unauthorized credentials show clear bilingual validation feedback without exposing customer data.

2. **Technician Dashboard (3-Tab Workspace)**:
   - Displays a compact top summary header showing workshop branding, live counts for Pending & Active orders, and the **বাংলা / EN** language toggle.
   - **Tab 1 — অপেক্ষমান (Pending)**: Lists new booking requests (`PENDING`) showing customer name, phone, selected fridge problems, appliance/brand, written **বাসার ঠিকানা**, preferred date/slot, and estimated BDT total. Features prominent one-tap **"অর্ডার কনফার্ম করুন" (`Confirm Order`)** and secondary cancel action.
   - **Tab 2 — চলমান (Active)**: Lists bookings in `CONFIRMED`, `ON_THE_WAY`, and `IN_PROGRESS` states. Each card displays the current stage pill, a direct **one-tap next-stage button** (e.g., `Confirm → টেকনিশিয়ান পথে আছেন → মেরামতের কাজ চলছে → কাজ সম্পন্ন`), and a high-contrast **"Open in Google Maps" (`গুগল ম্যাপে দিকনির্দেশনা`)** button that opens turn-by-turn navigation to the customer's pinned live location.
   - **Tab 3 — সম্পন্ন (Completed)**: Lists `COMPLETED` and `CANCELLED` orders with paid status badge, invoice ID, 7-day warranty dates, and quick invoice view/share.

3. **Technician Order Detail & Dispatch View**:
   - Tapping any order card opens the full dispatch view featuring:
     - **Interactive Map Preview**: Shows both the customer's live pin and workshop/technician hub pin with calculated distance (`km`) and ETA.
     - **5-Step Status Control Strip**: Visual stage selector (`অপেক্ষমান`, `নিশ্চিত হয়েছে`, `টেকনিশিয়ান পথে আছেন`, `মেরামতের কাজ চলছে`, `কাজ সম্পন্ন`) allowing clean one-tap progression and customer visibility sync.
     - **Customer Live Location & Navigation Card**: Visible whenever confirmed (`CONFIRMED`, `ON_THE_WAY`, `IN_PROGRESS`), displaying exact GPS coordinates, separate written **বাসার ঠিকানা** + landmark note, and the prominent **"Open in Google Maps"** navigation button.
     - **Quick Actions**: Direct Customer Call, WhatsApp update, Digital Invoice dialog, and Cancel (while still pending/confirmed).

4. **Provider Profile & Settings Tab**:
   - Displays verified technician identity, workshop contact numbers, **বাংলা / EN** switch, Technician PIN update form, and a guarded **Sign Out** button returning cleanly to the role selector.

### Visual Identity & Theme

- **Aesthetic Direction**: Utilitarian-crisp cold-tech service console built atop the existing **Parvez Refrigeration** design system so customer and provider experiences feel unmistakably like one cohesive brand.
- **Color Palette & Mood**: Uses existing semantic Material 3 tokens (`FrostCobalt` primary `#0B57D0` for action buttons and active navigation, `GlacierTeal` `#00798C` for transit/dispatch indicators, `SuccessEmerald` `#137333` for confirmation/Maps/completed badges, `WarningAmber` `#B06000` for pending alerts, and `MascotCrimson` `#D92D20` for cancellations; light `IceBackground` `#F6FAFD` and dark `DarkIceBackground` `#0B141E`).
- **Typography & Hierarchy**: Continues pairing `HindSiliguriFontFamily` for crisp Bengali & English UI copy with `PlusJakartaSansFontFamily` for numeric totals, invoice headers, and map coordinates, scaling strictly with `sp` and `dp`.
- **Component Styling & Ergonomics**: All buttons, stage pills, tabs, and navigation targets enforce a minimum **48dp** touch target with `NavigationBar` on compact screens (`< 600dp`), `NavigationRail` on tablets/foldables (`>= 600dp`), and full `WindowInsets.safeDrawing` edge-to-edge compliance.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Single App Dual-Shell Architecture vs. Separate App**
  - *Chosen Approach*: Keep one unified Android app that branches at session state into either `CustomerShell` or `TechnicianShell`.
  - *Why*: Matches the workshop's need for customers and technicians to share the same app install, branding, and real-time booking pipeline without maintaining two separate APKs.
  - *Alternatives Considered*: Building a separate technician companion app (rejected because cross-app updates and deployment double the maintenance overhead).

- **Decision 2 — Authorized Provider Cloud + Local Hybrid Dispatch Layer**
  - *Chosen Approach*: Enforce verified provider identity (`parvezhj1@gmail.com`) via `collectionGroup` queries in Firestore Security Rules for multi-device cloud sync, paired with local cross-user DataStore aggregation (`observeAllLocalBookings`) for offline/PIN technician sessions on the same device.
  - *Why*: Customers on external devices authenticate via Google Sign-In and write to Firestore, while local/PIN customers store bookings locally. Merging both streams in the Technician repository guarantees the technician sees live cloud bookings (when signed in with the provider Google account) and local test/device bookings seamlessly without breaking zero-trust rules.
  - *Alternatives Considered*: Moving all bookings into an open top-level `/bookings` collection (rejected because it weakens customer privacy isolation and breaks existing security rule guarantees).

- **Decision 3 — Status Progression Controls & Strict Navigation Gating**
  - *Chosen Approach*: Expose all 5 lifecycle stages (`PENDING → CONFIRMED → ON_THE_WAY → IN_PROGRESS → COMPLETED`) as one-tap transitions for the Technician, and gate the **"Open in Google Maps"** navigation action so it activates automatically upon booking confirmation (`CONFIRMED`, `ON_THE_WAY`, `IN_PROGRESS`).
  - *Why*: Respects the requirement that Google Maps navigation directions become actionable once the service technician confirms the request, while keeping pending requests visually focused on confirmation first.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Component Diagram

```
┌──────────────────────────────────────────────────────────────────────────┐
│                          App Entry & Auth Gate                           │
│   WelcomeIntroScreen ──▶ AuthScreen (Role Toggle: Customer │ Technician) │
└───────────────────────────────┬───────────────────────┬──────────────────┘
                                │                       │
                 Customer Role  │                       │  Technician Role
                                ▼                       ▼
┌───────────────────────────────────────┐ ┌────────────────────────────────┐
│          CustomerAppShell             │ │       TechnicianAppShell       │
│  Home · Book · My Bookings · Profile  │ │  Dashboard (3 Tabs) · Profile  │
└──────────────────┬────────────────────┘ └───────────────┬────────────────┘
                   │                                      │
                   ▼                                      ▼
┌───────────────────────────────────────┐ ┌────────────────────────────────┐
│          BookingRepository            │ │      TechnicianViewModel       │
│  (Owner-scoped Cloud + Local Store)   │ │ (Pending / Active / Completed) │
└──────────────────┬────────────────────┘ └───────────────┬────────────────┘
                   │                                      │
                   └──────────────┬───────────────────────┘
                                  ▼
┌──────────────────────────────────────────────────────────────────────────┐
│                     Unified Persistence & Security                       │
│  • Cloud Firestore: /users/{uid}/bookings/{id} + collectionGroup rules   │
│    (Owner read/create/cancel; Verified Provider read + status/ETA write) │
│  • Local DataStore: Encrypted credentials, Provider PIN hash, & cache    │
│  • External Intents: Google Maps Navigation, Phone Dialer, WhatsApp      │
└──────────────────────────────────────────────────────────────────────────┘
```

### Data Model & State

- **Session Role Model**: Extend session persistence with an explicit `UserRole` (`CUSTOMER`, `SERVICE_PROVIDER`), stored alongside remembered credentials and encrypted provider PIN hash in DataStore.
- **Provider Booking Stream (`TechnicianOrdersState`)**: Aggregates bookings into `Pending`, `Active` (`CONFIRMED`, `ON_THE_WAY`, `IN_PROGRESS`), and `Completed` (`COMPLETED`, `CANCELLED`) lists, preserving `userId` (the owning customer's UID) on every `RepairBooking` item so status updates target the exact `/users/{customerUid}/bookings/{bookingId}` document.
- **Firestore Security Rules & Blueprint Parity**:
  - Add `isServiceProvider()` helper checking verified provider email (`parvezhj1@gmail.com`).
  - Permit `collectionGroup("bookings")` reads (`match /{path=**}/bookings/{bookingId}`) exclusively for `isServiceProvider()`.
  - Permit `isServiceProvider()` updates on `/users/{userId}/bookings/{bookingId}` strictly scoped to `status`, `technicianName`, `technicianPhone`, `technicianLat`, `technicianLng`, `etaMinutes`, and `updatedAt` (preserving customer address, price, services, and `createdAt`).

### Interactive Component & State Mapping

- **Auth Role Toggle (`Customer` / `Technician`)**: Switches validation mode; Technician mode verifies either the hashed Technician PIN (paired with workshop email/phone) or Credential Manager Google Sign-In (`parvezhj1@gmail.com`), rejecting non-provider emails from entering the technician console.
- **3-Tab Filter (`Pending` / `Active` / `Completed`)**: Derives filtered lists reactively via `StateFlow` without re-querying Firestore on tab switches.
- **One-Tap Stage Transition Buttons**: Calls `BookingsRepository.updateBookingStatusByProvider(ownerUserId, bookingId, nextStatus)` wrapped in `Result<Unit>`, updating loading/busy flags and surfacing errors cleanly without crashing.
- **Open in Google Maps Action**: Enabled whenever `status` is `CONFIRMED`, `ON_THE_WAY`, or `IN_PROGRESS`; launches an Android `ACTION_VIEW` navigation intent targeting `google.navigation:q=<lat>,<lng>` with fallback to `https://www.google.com/maps/dir/?api=1&destination=<lat>,<lng>` so external Maps opens reliably on any device.
