# Parvez Refrigeration (Fridge Repair Service)
## Complete UI Screen Blueprint, User Manual, SRS & BRD

> **Important Note on Live Emulator Screenshots & PDF Export:**
> This workspace executes on a cloud build server without direct ADB or Streaming Emulator screenshot capture access. Accordingly, this document maps **100% of every Compose screen, sub-step, tab, and modal dialog** directly verified from the production Kotlin codebase, alongside a print-ready HTML edition (`/docs/Parvez_Refrigeration_Full_UI_Manual_SRS_BRD.html`) that converts cleanly to PDF via any browser's **Print → Save as PDF** (`Ctrl+P` / `Cmd+P`).

---

## Table of Contents
1. [Part 1 — Complete Application UI Inventory & Screen-by-Screen Map](#part-1--complete-application-ui-inventory--screen-by-screen-map)
   - Screen 1: Welcome / Onboarding (`WelcomeIntroScreen`)
   - Screen 2: Authentication Portal (`AuthScreen` — Login, Sign-Up, OTP, Reset Password)
   - Screen 3: Customer Home & Services Catalog (`HomeServicesScreen`)
   - Screen 4: 3-Step Customer Booking Wizard (`BookingFlowScreen` — Steps 1, 2, 3 & Location Dialog)
   - Screen 5: Customer Bookings List (`BookingsScreen` — Active & History Tabs)
   - Screen 6: Customer Live Tracking, Invoice, Reschedule & Cancel (`BookingTrackingScreen` + Modals)
   - Screen 7: Customer Profile & Settings (`ProfileScreen`)
   - Screen 8: Service Provider Dashboard (`TechnicianDashboardScreen` — Pending, Active, Completed)
   - Screen 9: Service Provider Order Detail (`TechnicianOrderDetailScreen`)
   - Screen 10: Service Provider Profile (`TechnicianProfileScreen` — Primary vs Custom Account)
   - Adaptive Tablet Navigation Rail (`>= 600dp`)
2. [Part 2 — Full End-User & Technician Manual](#part-2--full-end-user--technician-manual)
3. [Part 3 — Software Requirements Specification (SRS)](#part-3--software-requirements-specification-srs)
4. [Part 4 — Business Requirements Document (BRD)](#part-4--business-requirements-document-brd)

---

## Part 1 — Complete Application UI Inventory & Screen-by-Screen Map

### Navigation Architecture Overview

```text
[1. WelcomeIntroScreen] --("Proceed / এগিয়ে যান")--> [Auth Gate]
                                                       |
         +---(Not Signed In)---------------------------+
         v
[2. AuthScreen]
  |-- Role Tab: Customer (গ্রাহক) / Service Provider (সার্ভিস প্রোভাইডার)
  |-- Sub-screen 2A: Login (Email/Phone + Password/PIN + Google Sign-In)
  |-- Sub-screen 2B: Create Account (+) -> 2C: 4-Digit OTP Verification
  |-- Sub-screen 2D: Forgot Password -> 2C: OTP -> Reset Password
         |
         +---(Signed In: CUSTOMER)---------------------> [Customer Shell]
         |     |- Bottom Bar / Rail Tabs (4):
         |     |   [3. Home Services]  [4. Book Flow]  [5. Bookings]  [7. Profile]
         |     |- Detail Route: [6. Live Tracking]
         |     |   |- Modal 6A: CustomerInvoiceDialog (Receipt & Share)
         |     |   |- Modal 6B: RescheduleBookingDialog
         |     |   |- Modal 6C: Cancel Confirmation AlertDialog
         |
         +---(Signed In: SERVICE_PROVIDER)-------------> [Provider Shell]
               |- Bottom Bar / Rail Tabs (2):
               |   [8. Service Dashboard]  [10. Provider Profile]
               |- Detail Route: [9. Order Detail]
                   |- Modal 9A: CustomerInvoiceDialog
```

---

### Screen 1 — Welcome / Onboarding (`WelcomeIntroScreen`)
- **Theme:** Deep Dark Frost gradient (`DarkIceSurface` → `DarkIceBackground`) with safe-drawing edge-to-edge padding.
- **UI Blueprint:**
```text
+--------------------------------------------------+
| [ Dhaka Fridge Repair Badge ]     [ বাংলা / EN ] |
|                                                  |
|            +------------------------+            |
|            |    Hero Artwork        |            |
|            |   (img_app_front)      |            |
|            +------------------------+            |
|               Parvez Refrigeration               |
|          Trusted Fridge Repair at Doorstep       |
|                                                  |
|        "Expert Fridge Repair Service"            |
|   Fast technician dispatch across Dhaka metro    |
|                                                  |
|  +--------------------------------------------+  |
|  | (✓) Verified Technician                    |  |
|  | (🧾) Upfront Price Estimate                |  |
|  | (💵) Pay After Work                        |  |
|  +--------------------------------------------+  |
|                                                  |
|  [          Proceed / এগিয়ে যান ->           ]   |
+--------------------------------------------------+
```
- **Interactive Controls:** `LanguageTogglePill` (top-right), `welcome_proceed_button` (proceeds to Auth or active session).

---

### Screen 2 — Authentication Portal (`AuthScreen` — 4 Sub-Screens)

#### 2A. Login Sub-Screen (`AuthStep.LOGIN`)
```text
+--------------------------------------------------+
| (Logo) Parvez Refrigeration       [ বাংলা / EN ] |
|--------------------------------------------------|
|  [  Customer / গ্রাহক  ] [ Service Provider ]    |
|                                                  |
|                   ( Lock/Build )                 |
|         Welcome Back / টেকনিশিয়ান পোর্টাল        |
|                                                  |
|  [ Email or Mobile (01XXXXXXXXX)              ]  |
|  [ Password / 6-Digit PIN              (eye)  ]  |
|  (Provider only: "Default PIN: 123456...")       |
|  [ ] Remember Me               Forgot Password?  |
|                                                  |
|  [                Log In                      ]  |
|  ------------------ or continue --------------   |
|  [ G  Sign in with Google                     ]  |
|                                                  |
|  Don't have an account?                   ( + )  |
+--------------------------------------------------+
```
- **Rules & Behavior:**
  - Accepts BD mobile (`01XXXXXXXXX` or `+8801XXXXXXXXX`) or valid email.
  - Customer password login triggers **2C OTP Verification**; Service Provider password/PIN login signs directly into `TechnicianAppShell` upon match.
  - `Remember Me` defaults to `false`; saved passwords/PINs are encrypted locally via AES-GCM Keystore (`EncryptedSharedPreferences`/Keystore wrapper).
  - Provider Google Sign-In sets `googleProviderMode = true` after clearing prior local OTP session.

#### 2B. Create Account Sub-Screen (`AuthStep.CREATE_ACCOUNT`)
- **Fields:** Full Name (`signup_name_input`), Email or BD Phone (`signup_contact_input`), Password (`signup_password_input`, min 6 chars), Confirm Password (`signup_confirm_password_input`), `Remember Me` checkbox (`signup_remember_me_row`, default unchecked).
- **Actions:** `Create Account` (`create_account_submit_btn` → checks duplicate contact → routes to OTP), `Sign in with Google` (`google_auto_signup_btn`), Back arrow (`back_to_login_btn`).
- **Role Handling:** Available on **both** Customer and Service Provider tabs.

#### 2C. 4-Digit OTP Verification Sub-Screen (`AuthStep.OTP_VERIFY`)
- **Elements:** Contact target subtitle, clickable demo OTP preview pill (`otp_preview_pill` auto-fills generated 4-digit OTP), 4-box `ConnectedOtpDigitRow`, 30-second resend countdown / `Resend OTP` (`otp_resend_btn`), `Verify OTP` (`otp_verify_submit_btn`), Back arrow (`otp_back_btn`).

#### 2D. Forgot / Reset Password Sub-Screen (`AuthStep.RESET_PASSWORD`)
- **Trigger:** Tapping `Forgot Password?` after entering a registered email/phone → OTP verification → Reset Password card.
- **Fields:** New Password (`reset_new_password_input`), Confirm Password (`reset_confirm_password_input`), `Save & Login` (`reset_password_submit_btn`).

---

### Screen 3 — Customer Home & Services Catalog (`HomeServicesScreen`)
```text
+--------------------------------------------------+
| (Logo) Hello, <Name>              [ বাংলা / EN ] |
|        Parvez Refrigeration                      |
|--------------------------------------------------|
| [Active Booking Banner (if any)] -> [Track Now]  |
|--------------------------------------------------|
| [HERO BANNER: Pay After Work | Book Now | Review]|
|--------------------------------------------------|
| [TECHNICIAN CARD: Parvez Hossain (Photo + Verified|
|  Role: Service Technician | 8+ Yrs | 4.9★        |
|  01754-359069 | [Call] [WhatsApp] [Book Now]     |
|--------------------------------------------------|
| Repair Services & Estimate                       |
| [All] [Cooling] [Compressor & Gas] [Electrical]..|
| +----------------------------------------------+ |
| | (Icon) Fridge Issue Checkup            (✓)   | |
| | ৳350 | 30 mins | 1 week warranty             | |
| +----------------------------------------------+ |
| | ... 7 more repair service cards ...          | |
| +----------------------------------------------+ |
|======= Floating Bar (when >=1 selected) =========|
|  2 Selected • ৳1350–৳1850         [ Proceed -> ] |
+--------------------------------------------------+
| [Services]   [Book]   [Bookings]   [Profile]     |
+--------------------------------------------------+
```
- **Key Highlights:** Conditional `ActiveBookingQuickBanner`, Google Review shortcut (`GOOGLE_REVIEW_URL`), single verified phone number (`01754-359069` / `+8801754359069`), multi-select up to 10 services, sticky floating cost estimator bar (`proceed_booking_fab`).

---

### Screen 4 — 3-Step Customer Booking Wizard (`BookingFlowScreen`)

#### Step 1 (`currentStep == 0`): Appliance, Brand, Services & Photo
- **Fridge Brand Selector (`FlowRow`):** Walton, Samsung, LG, Singer, Sharp, Hitachi, Whirlpool, Marcel, Other.
- **Appliance Type Selector (`FlowRow`):** Single Door Fridge, Double Door / Frost-Free, Side-by-Side / Inverter, Deep / Chest Freezer, Commercial Chiller.
- **Service Checklist:** Multi-select catalog cards with BDT ranges.
- **Issue Notes (`OutlinedTextField`):** Optional fault symptoms.
- **Photo Attachment (`attach_photo_button`):** Uses zero-permission Android Photo Picker (`PickVisualMediaRequest`) with image thumbnail & remove button.

#### Step 2 (`currentStep == 1`): GPS Map, Dhaka Area / Custom Area & Schedule
- **Auto-Triggered Modal (`showLocationEnableDialog`):** Shown automatically when location permission or device GPS is off (`enable_location_dialog_confirm` / `enable_location_dialog_later`).
- **Live GPS Tracker Banner (`step2_location_tracker_banner`):** Active (emerald) vs Off (amber) with coordinates and quick Enable CTA.
- **Interactive Location Picker:** `GoogleMap` with clickable pin + marker when Maps API key is configured; otherwise `ServiceZoneCoverageRadarCard` showing nearest zone & workshop distance; overlaid with `Use Current Location` chip (`use_current_location_button`).
- **Area Selector (`DhakaAreaQuickChipsRow`):** 16 preset Dhaka/Metro zones (Gulshan/Banani, Badda/Rampura, Bashundhara/Baridhara, Khilgaon/Malibagh, Mirpur, Uttara, Dhanmondi, Mohammadpur, Farmgate/Tejgaon, Motijheel/Paltan, Old Dhaka/Wari, Jatrabari/Demra, Savar/Ashulia, Gazipur/Tongi, Narayanganj, Keraniganj) + **`+ Add Area`** chip.
  - Selecting `+ Add Area` opens inline custom area input (`custom_area_name_input` + `add_custom_area_button`), immediately updating `step2_header_area_chip`, `step2_live_location_card`, and `step2_selected_area_banner`. Custom chips show a delete `(×)` icon.
- **Customer Visit Form:** Selected Area banner, Customer Name (`booking_name_input`), Phone (`booking_phone_input`), House/Road/Floor Address (`booking_address_input`), Landmark, 3 Date cards (Today / Tomorrow / Day After), 4 Time Slots (Morning 9–12, Afternoon 12–4, Evening 4–8, Urgent within 90m), Issue Notes (`booking_step2_issue_notes_input`).

#### Step 3 (`currentStep == 2`): Estimate Summary & Confirmation
- Itemized selected services + Total Estimated BDT range.
- Payment-after-work & ৳350 inspection fee adjustment notice.
- Full verification summary: Brand & Appliance, Date & Time Slot, **Service Area (`step3_summary_area`)**, Address & Landmark, Live Location address/coordinates, Customer Phone, Issue Notes.
- **7-Day Warranty Preview:** Automatically calculated from `preferredDate + 1 day` through `+6 days`.
- **Confirm via WhatsApp Card (`confirm_via_whatsapp_button`):** Sends formatted pre-filled Bengali/English booking details + Google Maps pin link to `8801754359069`.
- **Primary Button (`confirm_booking_button`):** Submits booking to Firestore/LocalStore → navigates directly to `BookingTrackingScreen` with **Digital Invoice auto-opened**.

---

### Screen 5 — My Bookings List (`BookingsScreen`)
- **Tabs:** `Active` (`tab_active_bookings`: Pending, Confirmed, On The Way, In Progress) and `History` (`tab_history_bookings`: Completed, Cancelled).
- **Booking Cards (`booking_card_{id}`):**
  - `StatusPill` + `Paid` chip (when Completed) + BDT range
  - Service titles, Fridge Brand & Appliance Type
  - Preferred Date & Time Window
  - Invoice Number (`PR-XXXXXX`) + Warranty date window (unless Cancelled)
  - Service Area (`booking_card_area_{id}`), Address, arrow to Live Tracking
  - Completed cards also embed a `GoogleReviewPromptCard` (`history_completed_review_card_{id}`).
- **Empty State:** Friendly illustration + `Book Repair` CTA (`empty_bookings_cta`) on Active tab.

---

### Screen 6 — Live Tracking, Invoice, Reschedule & Cancel (`BookingTrackingScreen`)
- **Live Map & Telemetry Card:** Shows Customer marker (Red), Technician marker (Azure), GlacierTeal Polyline route, ETA (minutes), Distance (km via Haversine), Recenter button; or `tracking_map_fallback_card` with `View Route in Maps` button (`tracking_open_maps_route_button`) when Confirmed+.
- **Assigned Technician Card:** Parvez Hossain photo, label (`Service Technician`), phone `01754359069`, workshop address (`Badda Link Road, Gudaraghat, Gulshan, Dhaka - 1212`), **Call**, **WhatsApp**, and **Confirm Order via WhatsApp with Live Location** (`tracking_whatsapp_order_confirm_button`).
- **5-Step Service Progress Timeline:** `Pending Review` → `Confirmed` → `Technician On The Way` → `Repair In Progress` → `Completed`.
- **Completed Google Review Card (`completed_work_google_review_card`):** Shown when status is `COMPLETED`.
- **Order Details Card:** Service names, Brand & Appliance, Estimated Charge (`Pay after work` or `Paid`), Customer Name & Phone (`tracking_customer_contact`), Service Area (`tracking_service_area`), Address & Landmark, Clean Issue Notes, Live Google Maps Directions Card (`tracking_live_location_directions_card`, clickable once Confirmed+).
- **Warranty & Invoice Box:** 7-day warranty window + **`View Invoice`** (`tracking_view_invoice_button`).
- **Customer Action Bar:**
  - `Reschedule` (`reschedule_booking_button`) — enabled on `PENDING` bookings.
  - `Cancel Booking` (`cancel_booking_button`) — enabled on `PENDING` or `CONFIRMED` bookings.

#### Sub-Modals on Screen 6:
1. **Modal 6A — Digital Invoice Dialog (`CustomerInvoiceDialog`):**
   - Cream paper watermarked receipt (`InvoicePaper`), Mascot logo, clickable Google Map badge, Invoice ID (`PR-XXXXXX`), Gold-bordered Date box, Customer "To:" block (Name, Phone, Address + Landmark + Area), numbered itemized services & charges, Total Bill, Payment Status (`Pay After Work` / `Paid`), Italic 7-day Warranty clause, red alert icon + dashed Warranty End Date stamp, Shop Address, clickable Phone `01754359069`, bKash / Send Money / Nagad payment badges, Signature (`------ Parvez ------ / Service Technician`), **Share Invoice** (`invoice_share_button`, shares rendered receipt/text via Android `FileProvider` & Share Sheet) and **Close** (`invoice_close_button`).
2. **Modal 6B — Reschedule Dialog (`RescheduleBookingDialog`):**
   - Displays read-only Fridge Brand & Area pill (`reschedule_area_brand_pill`), 3 Date chips, 4 Time Slot pills, Phone, Landmark, Clean Issue Notes (without polluting brand/area header), Save & Cancel.
3. **Modal 6C — Cancel Confirmation AlertDialog:**
   - Confirms irreversible cancellation (`status = CANCELLED`).

---

### Screen 7 — Customer Profile & Settings (`ProfileScreen`)
- **Header Card:** Person avatar, Customer Display Name, Email or Phone.
- **Language Card:** Instant `LanguageTogglePill` (`বাংলা / EN`).
- **Saved Contact & Address Card:** Editable Name, Phone, Default Address + `Save Profile` (`save_profile_button`) synced to Firestore `/users/{uid}` or local DataStore.
- **Direct Support Card (`profile_direct_support_card`):** Phone `01754359069`, Workshop address, Call & WhatsApp buttons.
- **Service Policy Card:** Transparent pricing, ৳350 inspection fee waiver on repair, 1-week service warranty.
- **Sign Out (`sign_out_button`):** Clears Credential Manager Google session + local OTP session.

---

### Screen 8 — Service Provider Dashboard (`TechnicianDashboardScreen`)
- **Top Header:** `Verified Provider Portal` badge, `Service Dashboard` title, `LanguageTogglePill`.
- **Local PIN Notice Banner (if local session):** Advises syncing with `parvezhj1@gmail.com` via Google Sign-In to view all cross-customer cloud orders.
- **3 Live Summary Stat Chips:** `Pending`, `Active`, `Completed` counts.
- **3 Filter Tabs:** `Pending (n)` (`tech_tab_pending`), `Active (n)` (`tech_tab_active`), `Completed (n)` (`tech_tab_completed`).
- **Provider Order Cards (`tech_order_card_{id}`):**
  - StatusPill, BDT range, Chevron to detail view
  - Service Titles, Brand & Appliance
  - Customer Name & Phone + one-tap **Call** (`tech_call_{id}`) & **WhatsApp** (`tech_whatsapp_{id}`) icons
  - Preferred Date & Time Slot
  - Highlighted **Service Area Chip** (`tech_order_area_{id}`)
  - Home Address & Landmark, Issue Notes, Live GPS Coordinates
  - **`Open in Google Maps`** button (`tech_open_maps_{id}` — visible on `CONFIRMED`, `ON_THE_WAY`, `IN_PROGRESS`)
  - One-tap next-stage progression button (`Confirm Order` → `Start Route` → `Start Repair` → `Complete Repair`) + `Cancel` button (on `PENDING`).

---

### Screen 9 — Service Provider Order Detail (`TechnicianOrderDetailScreen`)
- **Map Header:** Dual-pin Map (Customer Red + Technician Azure + Polyline) or fallback GPS coordinates box.
- **Customer Location Card:** Highlighted Service Area (`tech_detail_service_area`), Address & Landmark, GPS coordinates, `Open in Google Maps` navigation button (`tech_detail_open_maps_button`, unlocked for Confirmed+).
- **Customer Info Card:** Name, Phone, Call & WhatsApp buttons.
- **Order Status Control Card:** Interactive 5-step timeline (tap valid next step directly) + full-width Primary Next Status button (`tech_detail_next_status_button`) + Cancel button (`tech_detail_cancel_button`).
- **Service Summary & Invoice Card:** Itemized service summary, Appliance & Brand, Schedule, Charge range, Clean Issue Notes, **`View Invoice`** button (`tech_detail_invoice_button` launching Modal 6A `CustomerInvoiceDialog`).

---

### Screen 10 — Service Provider Profile (`TechnicianProfileScreen`)
Renders **two distinct modes** based on authenticated contact identity:

#### Mode 10A — Primary Workshop Technician (`parvezhj1@gmail.com` / `01754359069` / `01609495771`)
- Parvez Hossain circular photo (`R.drawable.technician_parvez`), Verified blue badge, role `"সার্ভিস টেকনিশিয়ান"` / `"Service Technician"`, email (if `@`).
- **Workshop Contact & Address Card (`tech_profile_contact_address_card`):** Phone `01754359069`, Badda Link Road address, Call & WhatsApp buttons.
- **Language Setting Card:** `LanguageTogglePill`.
- **Cloud Sync Card (when in local PIN session):** `Sync with Google` (`tech_sync_google_button`).
- **Change Technician PIN Card:** New 6-digit PIN + Confirm PIN + `Save PIN` (`tech_save_pin_button`).
- **Sign Out (`tech_sign_out_button`)**.

#### Mode 10B — Custom Registered Provider (Any other Phone or Gmail account)
- Generic Person Avatar (`tech_custom_avatar_icon`), User's own registered `displayName`, role `"সার্ভিস টেকনিশিয়ান"` / `"Service Technician"`, user's own email/phone.
- **Account Details Card (`tech_custom_provider_info_card`):** Displays only the provider's own Name, Contact, and role notice. Parvez Hossain's photo, `01754359069`, workshop address card, and PIN management card are strictly hidden.
- **Language Setting Card**, optional **Cloud Sync Card** (if local session), and **Sign Out (`tech_sign_out_button`)**.

---

### Responsive & Adaptive Chrome (`>= 600dp` Width)
- On phones (`< 600dp`): Material 3 `NavigationBar` at the bottom (4 tabs for Customer, 2 tabs for Service Provider) on top-level tabs; hidden on detail/flow screens (`BookingFlow`, `BookingTracking`, `TechnicianOrderDetail`).
- On tablets / foldables (`>= 600dp`): Automatically switches to a left-side Material 3 `NavigationRail`, with centered `widthIn(max = 720dp / 760dp)` content containers.

---

## Part 2 — Full End-User & Technician Manual

### Section A — Customer User Manual (গ্রাহক ব্যবহার নির্দেশিকা)

#### 1. Getting Started & Language Switching
1. Launch **Fridge Repair Service** (`Parvez Refrigeration`).
2. Tap **`বাংলা / EN`** at the top-right of any screen at any time to switch between **Bengali** and **English** instantly. Your choice is saved automatically.
3. Tap **Proceed / এগিয়ে যান** on the Welcome screen.

#### 2. Creating an Account & Logging In
- **New Account (`+`):** Tap the **`+`** icon below the login card, enter your **Full Name**, **Mobile Number (`01XXXXXXXXX`)** or **Email**, and a **Password (minimum 6 characters)**. Tap **Create Account**, read/tap the **4-digit OTP preview pill** (or type the 4-digit OTP), and tap **Verify OTP**.
- **Password Login:** Enter your registered phone/email and password, optionally check **Remember Me**, tap **Log In**, and complete 4-digit OTP verification.
- **Google One-Tap Login:** Tap **Sign in with Google** to authenticate immediately with your Google account and sync bookings to the cloud.
- **Forgot Password:** Enter your registered email/phone on the Login screen, tap **Forgot Password?**, verify the 4-digit OTP, and set a new password.

#### 3. Browsing Services & Pricing
- On the **Services** tab, view the technician badge (**Parvez Hossain — Service Technician, `01754359069`**), filter by category (**All**, **Cooling**, **Compressor & Gas**, **Electrical**, **Door & Maintenance**), and tap one or more service cards to select up to 10 items.
- Watch the bottom floating bar calculate your combined **৳ estimate** in real time, then tap **Proceed**.

#### 4. Booking a Technician Visit (3 Steps)
1. **Step 1 — Fridge & Issue:** Pick your **Fridge Brand** (e.g., Walton, Samsung, LG) and **Appliance Type** (Single Door, Double Door, Side-by-Side, Deep Freezer, Commercial), adjust selected services, write optional issue notes, and optionally attach a photo using **Attach Fridge Photo** (no broad storage permission required). Tap **Next**.
2. **Step 2 — Map, Area & Time:**
   - Allow GPS location when prompted so your exact pin and street address populate automatically (or tap a point on the map / **Use Current Location**).
   - Select your **Service Area** from 16 Dhaka/Metro zones, OR tap **`+ Add Area`** to enter and save a custom area name.
   - Confirm your **Name**, **Mobile Number**, **House/Road/Flat Address**, optional **Landmark**, **Preferred Date** (Today / Tomorrow / Day After), and **Time Slot** (Morning, Afternoon, Evening, or Urgent 90-minute visit). Tap **Next**.
3. **Step 3 — Estimate & Confirmation:**
   - Review itemized charges, service area, warranty dates (1 week starting the day after booking), and payment terms (**Pay after work**; ৳350 inspection fee waived if repaired).
   - Optionally tap **Confirm Order via WhatsApp** to message details and GPS pin directly, and tap **Confirm Booking** to submit your order.

#### 5. Tracking Orders, Viewing Invoices, Rescheduling & Cancelling
- Immediately after booking, your **Digital Invoice** opens automatically (`PR-XXXXXX`). You can tap **Share Invoice** to send it as an image/receipt or reopen it anytime from **Bookings → Select Booking → View Invoice**.
- On **Live Technician Tracking**, view the 5-stage progress timeline, technician distance & ETA, direct **Call / WhatsApp** buttons, and (once Confirmed) the clickable **Live Location Directions** card.
- For **Pending** orders, tap **Reschedule** to update date, time slot, phone, landmark, or notes.
- For **Pending** or **Confirmed** orders, tap **Cancel Booking** and confirm in the popup dialog.
- After an order reaches **Completed**, a **Google Review** prompt appears on both the Tracking screen and History card.

#### 6. Managing Profile & Signing Out
- Open the **Profile** tab to update your default Name, Phone, and Address (auto-prefills future bookings), switch language, contact direct workshop support (`01754359069`), or tap **Sign Out**.

---

### Section B — Service Provider Manual (টেকনিশিয়ান পোর্টাল নির্দেশিকা)

#### 1. Signing In as a Service Provider
1. On the Login screen, switch the top role selector to **Service Provider (সার্ভিস প্রোভাইডার)**.
2. **Workshop Owner (`parvezhj1@gmail.com` / `01754359069`):** Sign in with phone/email + 6-digit PIN (default `123456`) for local/on-device dispatch, OR tap **Sign in with Google** with `parvezhj1@gmail.com` to stream all cross-customer bookings in real time via Cloud Firestore.
3. **Other Technicians:** Tap **`+`** on the Service Provider tab to register your own phone/email account or sign in with Google. Your Provider Profile will display your own registered name and contact details.

#### 2. Managing Orders on Service Dashboard
- Monitor live totals across **Pending**, **Active**, and **Completed** summary chips and tabs.
- Each card highlights the customer's **Service Area chip**, fridge brand/type, phone number (with instant **Call** and **WhatsApp** icons), full address, GPS coordinates, and estimated charge.
- Tap **Confirm Order** on a Pending card to accept the job (or **Cancel** to decline).
- Once an order is **Confirmed**, **On The Way**, or **In Progress**, the **Open in Google Maps** navigation button unlocks directly on the card and Order Detail screen.

#### 3. Updating Job Status & Viewing Invoices
- Tap any order card to open **Order Detail**, inspect the route map and customer details, tap the next timeline step or primary button (`Start Route` → `Start Repair` → `Complete Repair`), and tap **View Invoice** to inspect or share the customer's receipt.

#### 4. Provider Profile & PIN Security
- Open the **Provider** tab to switch language, sync a local session with Google, sign out, or (for the primary workshop technician) change the 6-digit login PIN.

---

## Part 3 — Software Requirements Specification (SRS)

### 3.1 Introduction & Scope
- **Product Name:** Fridge Repair Service (`Parvez Refrigeration`)
- **Platform & Target SDK:** Android (Kotlin, Jetpack Compose, Material Design 3), `applicationId = "com.aistudio.fridgerepair.pvrzbx"`, `namespace = "com.example"`.
- **Purpose:** Connect residential and commercial refrigerator owners across Greater Dhaka with verified doorstep repair services, transparent upfront estimates, GPS-pinned dispatch, digital warranty invoices, and a real-time Service Provider portal.

### 3.2 System Architecture & Tech Stack
- **UI Layer:** Jetpack Compose + Material 3 (`ParvezFridgeTheme`, custom light/dark frost color palette), Navigation Compose (`NavHost`), `collectAsStateWithLifecycle()`.
- **State Management:** MVVM (`LanguageViewModel`, `BookingFlowViewModel`, `BookingsViewModel`, `TechnicianViewModel`).
- **Persistence & Cloud Backend:**
  - **Cloud Firestore:** `/users/{userId}` profiles, `/users/{userId}/bookings/{bookingId}` bookings, and `collectionGroup("bookings")` cross-customer provider dispatch.
  - **Local DataStore (`AppPreferencesRepository`):** Language preference, encrypted `Remember Me` credentials (AES-GCM via Android Keystore), PBKDF2/HMAC-hashed local account registry & 6-digit provider PIN, OTP session persistence, custom Dhaka zones, and offline/local-session booking storage.
- **Authentication:** Firebase Auth + Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) + Local Email/BD-Phone & 4-digit OTP workflow.

### 3.3 Functional Requirements

| ID | Module | Requirement Description |
| :--- | :--- | :--- |
| **FR-01** | Onboarding & i18n | The app shall launch with `WelcomeIntroScreen` and support instant runtime switching between Bengali (`BN`) and English (`EN`), persisted via DataStore. |
| **FR-02** | Dual-Role Auth | `AuthScreen` shall allow switching between `CUSTOMER` and `SERVICE_PROVIDER` roles on Login, Create Account (`+`), OTP Verify, and Password Reset flows. |
| **FR-03** | Contact Validation | Authentication and booking forms shall accept valid emails or normalized Bangladeshi mobile numbers (`01[3-9]XXXXXXXX` / `+8801[3-9]XXXXXXXX`). |
| **FR-04** | Credential Storage | `Remember Me` shall default to `false` on new sign-ups and encrypt saved secrets via Android Keystore before writing to DataStore. |
| **FR-05** | Google Sign-In | Both roles shall support Google Sign-In via Jetpack Credential Manager; customer sign-in sets `googleProviderMode=false`, provider sign-in clears local OTP session first and sets `googleProviderMode=true`. |
| **FR-06** | Service Catalog | `HomeServicesScreen` shall display 8 catalog services across 5 categories (`ALL`, `COOLING`, `COMPRESSOR`, `ELECTRICAL`, `BODY`) with BDT price ranges, durations, and 7-day warranty badges. |
| **FR-07** | Multi-Service Selection | Users may select 1–10 services; a floating bar shall calculate real-time combined minimum/maximum BDT estimates and pre-populate Step 1 of `BookingFlowScreen`. |
| **FR-08** | Appliance & Photo Picker | Step 1 shall capture `FridgeBrand` (9 choices), `ApplianceType` (5 choices), selected service IDs, issue notes, and optional photo via zero-permission `PickVisualMedia`. |
| **FR-09** | Live GPS & Map Picker | Step 2 shall check location permission and GPS status on entry, prompt enablement if off, fetch coordinates via `FusedLocationProviderClient`, reverse-geocode addresses, and allow map pin tapping or fallback radar display when Maps key is absent. |
| **FR-10** | Service Zones & Custom Area | Step 2 shall provide 16 preset Greater Dhaka zones plus an inline `+ Add Area` custom zone creator/remover; custom/preset areas shall propagate visibly across Step 2, Step 3, Bookings, Tracking, Reschedule, Invoice, and Provider screens. |
| **FR-11** | Schedule & Booking Submit | Step 2/3 shall validate customer name, >=6-char phone, >=3-char address, date (`today+0..2`), and time slot (`MORNING`, `AFTERNOON`, `EVENING`, `URGENT`), then create a `PENDING` booking and auto-open the Invoice on Tracking. |
| **FR-12** | WhatsApp Order Dispatch | Step 3 and `BookingTrackingScreen` shall build formatted bilingual WhatsApp payloads including invoice ref, services, brand/type, area, address, GPS coordinates, and Google Maps link targeting `8801754359069`. |
| **FR-13** | Booking Lifecycle & Reschedule | Customers may view Active vs History tabs, track 5-step progress, reschedule `PENDING` orders (date, slot, phone, landmark, notes), and cancel `PENDING`/`CONFIRMED` orders. |
| **FR-14** | Digital Invoice & Warranty | Every non-cancelled booking shall generate invoice ID `PR-<6CHARS>` and a 7-day warranty window starting `preferredDate + 1 day` through `+6 days`, with `FileProvider`-backed share export. |
| **FR-15** | Provider Queue & Transitions | Authorized cloud provider (`parvezhj1@gmail.com`) shall observe all customer bookings via `collectionGroup("bookings")` merged with local bookings; providers advance orders strictly along `PENDING -> CONFIRMED -> ON_THE_WAY -> IN_PROGRESS -> COMPLETED` (or `CANCELLED` from Pending/Confirmed). |
| **FR-16** | Google Maps Navigation Unlock | `Open in Google Maps` turn-by-turn navigation shall unlock on Provider Dashboard, Provider Order Detail, and Customer Live Tracking only when status is `CONFIRMED`, `ON_THE_WAY`, or `IN_PROGRESS`. |
| **FR-17** | Provider Profile Isolation | `TechnicianProfileScreen` shall display Parvez Hossain's photo, workshop address (`Badda Link Road, Gudaraghat, Gulshan, Dhaka - 1212`), phone (`01754359069`), and 6-digit PIN editor **only** for primary workshop contacts; custom providers shall see their own avatar, registered name, `"Service Technician"` role, and own contact card. |
| **FR-18** | Google Review Integration | Completed orders and Home Banner shall link to `https://g.page/r/CXAfdG37CSlsEBE/review`. |

### 3.4 Data Models & Firestore Security Rules
- **Collections:**
  - `/users/{userId}` (`UserProfile`): Owner-only read/write, schema-enforced timestamps & lat/lng bounds.
  - `/users/{userId}/bookings/{bookingId}` (`RepairBooking`): Owner create (`status == 'PENDING'`), owner cancel (`PENDING`/`CONFIRMED` -> `CANCELLED`) or reschedule (`PENDING` fields only), verified provider status/telemetry update (`isServiceProvider()` requires verified `parvezhj1@gmail.com`), delete permanently denied (`allow delete: if false`).
  - `/{path=**}/bookings/{bookingId}`: CollectionGroup read restricted to `isServiceProvider()`.

### 3.5 Non-Functional Requirements
- **Security:** Zero hardcoded API keys in Kotlin source (`MAPS_API_KEY` injected via manifest placeholder; Firebase provisioned config); salted PBKDF2/SHA-256 credential hashing; Android Keystore AES-GCM encryption for remembered login secrets; strict Firestore zero-trust rules.
- **Play Policy Compliance:** No `READ_MEDIA_IMAGES`/`READ_EXTERNAL_STORAGE` (uses `PickVisualMedia`); least-privilege runtime location permissions; no dynamic code loading.
- **Accessibility & Responsiveness:** Edge-to-edge `WindowInsets`, >=48dp minimum interactive targets (`minimumInteractiveComponentSize()`), TalkBack `contentDescription` and merged semantics on summary cards, adaptive `NavigationBar` (<600dp) vs `NavigationRail` (>=600dp).

---

## Part 4 — Business Requirements Document (BRD)

### 4.1 Executive Summary & Business Problem
- **Business Entity:** Parvez Refrigeration (Lead Technician: Parvez Hossain, Gudaraghat, Badda Link Road, Gulshan, Dhaka - 1212; Hotline/WhatsApp: `01754359069`).
- **Problem Statement:** Urban households and commercial shops face opaque pricing, unreliable technician arrival times, unclear service coverage, and missing post-repair warranty proof when booking fridge repairs via phone calls alone.
- **Solution:** A dual-portal bilingual mobile platform delivering upfront BDT price estimates, doorstep GPS pinning, instant digital warranty invoices, WhatsApp-assisted dispatch, and structured order lifecycle management.

### 4.2 Business Objectives & KPIs
1. **Standardized Pricing Transparency:** Eliminate upfront price friction by publishing clear ৳ ranges across 8 core fridge repair services and a ৳350 inspection fee policy (waived upon repair).
2. **Dispatch Accuracy & Speed:** Reduce address-finding delays by capturing GPS pins + 16 preset Dhaka/Metro zones + custom area tags, unlocking one-tap Google Maps navigation once confirmed.
3. **Trust & Retention:** Guarantee a **7-day (1-week) service warranty** backed by an auto-generated, shareable digital invoice (`PR-XXXXXX`) and post-completion Google Review prompts.
4. **Operational Scalability:** Support both the primary workshop technician (`parvezhj1@gmail.com` / `01754359069`) and newly onboarded custom service providers with isolated profile views.

### 4.3 Pricing & Service Catalog Matrix

| Service ID | English Title | Bengali Title | Estimate (BDT) | Duration | Warranty |
| :--- | :--- | :--- | :---: | :---: | :---: |
| `checkup_diagnosis` | Fridge Issue Checkup | ফ্রিজ সমস্যা চেকআপ | ৳350 | 30 mins | 1 week |
| `not_cooling` | Cooling Issue Diagnosis & Fix | ফ্রিজ ঠাণ্ডা না হওয়া সমাধান | ৳1000–৳1500 | 1 hr | 1 week |
| `gas_refill` | Refrigerant Gas Refill (R600a / R134a) | ফ্রিজের গ্যাস রিফিল ও লিক চেক | ৳3500–৳4500 | 4–5 hrs | 1 week |
| `compressor_repair` | Compressor & Relay Overload Repair | কম্প্রেসার ও রিলে-ওভারলোড মেরামত | ৳1800–৳5500 | 1 hr | 1 week |
| `thermostat_pcb` | Thermostat, Sensor & Inverter PCB | থার্মোস্ট্যাট, সেন্সর ও সার্কিট রিপেয়ার | ৳2000–৳5000 | 1 hr 50 mins | 1 week |
| `water_leakage` | Drain Block & Water Leakage Fix | ড্রেইন ব্লক ও পানি পড়া সমাধান | ৳1000–৳1500 | 1 hr 50 mins | 1 week |
| `door_gasket` | Door Gasket & Seal Replacement | ডোর রাবার (গ্যাসকেট) পরিবর্তন | ৳3000–৳5000 | 2 hrs | 1 week |
| `deep_servicing` | Full Deep Fridge & Coil Servicing | সম্পূর্ণ ফ্রিজ ও কয়েল ক্লিনিং সার্ভিসিং | ৳1000–৳1500 | 2 hrs 50 mins | 1 week |

### 4.4 Geographic Service Coverage & ETA Policy
- **16 Preset Metro Zones:** Gulshan/Banani (30–45m), Badda/Rampura (20–35m), Bashundhara/Baridhara (25–40m), Khilgaon/Malibagh (25–40m), Mirpur (35–50m), Uttara (40–60m), Dhanmondi (30–45m), Mohammadpur (35–50m), Farmgate/Tejgaon (25–40m), Motijheel/Paltan (35–50m), Old Dhaka/Wari (40–55m), Jatrabari/Demra (40–60m), Savar/Ashulia (60–90m), Gazipur/Tongi (50–75m), Narayanganj (55–80m), Keraniganj (45–70m).
- **Custom Area Support:** Customers outside preset labels can add custom neighborhoods (default ETA 35–60 mins).

### 4.5 Core Business Rules
1. **Pay After Work:** Customers pay in cash or via bKash/Nagad Send Money after repair completion.
2. **Inspection Waiver:** ৳350 visit charge applies only for checkup without proceeding with repair.
3. **Warranty Calculation:** Every completed/scheduled order receives a 7-day warranty window starting the calendar day after the scheduled service date (`Day +1` to `Day +7`).
4. **Single Official Hotline:** All workshop cards, customer tracking, and digital invoices display a single verified support number (`01754359069`).
5. **Cancellation & Modification Cutoff:** Rescheduling is allowed while `PENDING`; cancellation is allowed until `CONFIRMED` (locked once `ON_THE_WAY` or later).
6. **Provider Privacy & Isolation:** Custom service provider accounts must never expose primary workshop owner PII or workshop PIN controls.
