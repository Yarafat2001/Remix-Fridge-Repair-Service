package com.example.data.model

enum class FridgeBrand(val displayName: String, val isOther: Boolean = false) {
  WALTON("Walton"),
  SAMSUNG("Samsung"),
  LG("LG"),
  SINGER("Singer"),
  SHARP("Sharp"),
  HITACHI("Hitachi"),
  WHIRLPOOL("Whirlpool"),
  MARCEL("Marcel"),
  OTHER("Other", isOther = true),
}

data class ServiceZone(
  val id: String,
  val titleEn: String,
  val titleBn: String,
  val etaEn: String,
  val etaBn: String,
  val etaMinutes: Long,
  val lat: Double,
  val lng: Double,
  val isCustom: Boolean = false,
)

enum class ServiceCategory(val titleEn: String, val titleBn: String) {
  ALL("All", "সব সার্ভিস"),
  COOLING("Cooling", "কুলিং সমস্যা"),
  COMPRESSOR("Compressor & Gas", "কম্প্রেসার ও গ্যাস"),
  ELECTRICAL("Electrical", "ইলেকট্রিক্যাল"),
  BODY("Door & Maintenance", "ডোর ও সার্ভিসিং"),
}

data class ServiceCatalogItem(
  val id: String,
  val category: ServiceCategory,
  val titleEn: String,
  val titleBn: String,
  val symptomEn: String,
  val symptomBn: String,
  val estimatedMinBdt: Long,
  val estimatedMaxBdt: Long,
  val durationMinutes: Int,
  val durationLabelEn: String,
  val durationLabelBn: String,
  val warrantyDays: Int,
  val warrantyLabelEn: String,
  val warrantyLabelBn: String,
)

enum class UserRole {
  CUSTOMER,
  SERVICE_PROVIDER,
}

object ParvezServiceCatalog {
  const val SHOP_NAME_EN = "Parvez Refrigeration"
  const val SHOP_NAME_BN = "পারভেজ রেফ্রিজারেশন"
  const val TECHNICIAN_NAME_EN = "Parvez Hossain"
  const val TECHNICIAN_NAME_BN = "পারভেজ হোসেন"
  const val TECHNICIAN_PHONE = "+8801754359069"
  const val TECHNICIAN_PHONE_DISPLAY = "01754-359069"
  const val TECHNICIAN_PHONE_RAW_DISPLAY = "01754359069"
  const val SHOP_PHONE_SECONDARY = "+8801609495771"
  const val SHOP_PHONE_SECONDARY_DISPLAY = "01609495771"
  const val SHOP_PHONES_COMBINED_DISPLAY = "$SHOP_PHONE_SECONDARY_DISPLAY / $TECHNICIAN_PHONE_RAW_DISPLAY"
  const val TECHNICIAN_WHATSAPP_NUMBER = "8801754359069"
  const val PROVIDER_EMAIL = "parvezhj1@gmail.com"
  const val DEFAULT_PROVIDER_PIN = "123456"
  const val SHOP_ADDRESS_EN = "Badda Link Road, Gudaraghat, Gulshan, Dhaka - 1212"
  const val SHOP_ADDRESS_BN = "বাড্ডা লিংক রোড, গুদারাঘাট, গুলশান, ঢাকা - ১২১২"
  const val TECHNICIAN_SIGNATURE_EN = "Parvez"
  const val TECHNICIAN_SIGNATURE_BN = "পারভেজ"
  const val GOOGLE_REVIEW_URL = "https://g.page/r/CXAfdG37CSlsEBE/review"
  // Badda Link Road, Gudaraghat, Gulshan, Dhaka - 1212
  const val HUB_LAT = 23.7795
  const val HUB_LNG = 90.4220
  const val DEFAULT_CUSTOMER_LAT = 23.7461
  const val DEFAULT_CUSTOMER_LNG = 90.3742
  const val BD_MIN_LAT = 20.34
  const val BD_MAX_LAT = 26.64
  const val BD_MIN_LNG = 88.01
  const val BD_MAX_LNG = 92.68
  const val INSPECTION_FEE_BDT = 350L
  const val BASE_SERVICE_CHARGE_BDT = 1000L

  fun isWithinBangladesh(lat: Double, lng: Double): Boolean =
    lat.isFinite() &&
      lng.isFinite() &&
      lat in BD_MIN_LAT..BD_MAX_LAT &&
      lng in BD_MIN_LNG..BD_MAX_LNG

  fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
        kotlin.math.cos(Math.toRadians(lat1)) *
        kotlin.math.cos(Math.toRadians(lat2)) *
        kotlin.math.sin(dLon / 2) *
        kotlin.math.sin(dLon / 2)
    val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
    return ((r * c) * 10.0).let { kotlin.math.round(it) } / 10.0
  }

  fun estimateDhakaTravelMinutes(distanceKm: Double): Long {
    if (!distanceKm.isFinite() || distanceKm < 0.0) return 25L
    return kotlin.math.round(distanceKm * 4.5 + 8.0).toLong().coerceIn(5L, 120L)
  }

  fun findZoneByHint(hint: String): ServiceZone? {
    val clean = hint.trim()
    if (clean.isEmpty()) return null
    return dhakaZones.firstOrNull { zone ->
      zone.id.equals(clean, ignoreCase = true) ||
        zone.titleEn.equals(clean, ignoreCase = true) ||
        zone.titleBn.equals(clean, ignoreCase = true)
    }
  }

  fun nearestDhakaZone(
    lat: Double,
    lng: Double,
    maxDistanceKm: Double = 6.0,
  ): ServiceZone? {
    if (!isWithinBangladesh(lat, lng)) return null
    val closest = dhakaZones.minByOrNull { zone -> haversineKm(lat, lng, zone.lat, zone.lng) } ?: return null
    return closest.takeIf { haversineKm(lat, lng, it.lat, it.lng) <= maxDistanceKm }
  }

  fun findBangladeshLocationByHint(hint: String): Pair<Double, Double>? {
    val clean = hint.trim()
    if (clean.isEmpty()) return null
    findZoneByHint(clean)?.let { return it.lat to it.lng }

    val lower = clean.lowercase()
    bangladeshPlaceCoords.firstOrNull { (names, _) ->
      names.any { it.equals(lower, ignoreCase = true) }
    }?.let { return it.second }

    // Match if the user typed an address/place containing a district or neighborhood name
    // e.g. "কুমিল্লা সদর", "Sylhet Zindabazar", "বাড্ডা লিংক রোড"
    dhakaZones.firstOrNull { zone ->
      lower.contains(zone.titleBn.lowercase()) ||
        zone.titleEn.lowercase().split("/").any { part ->
          val token = part.trim()
          token.length >= 4 && lower.contains(token)
        }
    }?.let { return it.lat to it.lng }

    return bangladeshPlaceCoords.firstOrNull { (names, _) ->
      names.any { token -> token.length >= 3 && lower.contains(token) }
    }?.second
  }

  fun sanitizeCustomerLocation(
    lat: Double,
    lng: Double,
    areaHint: String = "",
  ): Pair<Double, Double> {
    if (isWithinBangladesh(lat, lng)) return lat to lng
    val matchedByHint = findBangladeshLocationByHint(areaHint)
    return matchedByHint ?: (DEFAULT_CUSTOMER_LAT to DEFAULT_CUSTOMER_LNG)
  }

  fun sanitizeTechnicianLocation(lat: Double, lng: Double): Pair<Double, Double> =
    if (isWithinBangladesh(lat, lng)) lat to lng else HUB_LAT to HUB_LNG

  fun isPrimaryProviderEmail(rawEmail: String?): Boolean {
    val clean = rawEmail?.trim()?.lowercase().orEmpty()
    return clean.isNotEmpty() && clean == PROVIDER_EMAIL
  }

  fun isAuthorizedProviderEmail(rawEmail: String?): Boolean =
    isPrimaryProviderEmail(rawEmail)

  fun normalizePhoneKey(raw: String): String {
    val compact = raw.trim().replace(Regex("[\\s\\-()]"), "")
    return when {
      Regex("^01[3-9]\\d{8}$").matches(compact) -> compact
      Regex("^\\+?8801[3-9]\\d{8}$").matches(compact) -> compact.substring(compact.indexOf("01"))
      else -> raw.trim().lowercase()
    }
  }

  fun isPrimaryProviderContact(rawContact: String): Boolean {
    val normalized = normalizePhoneKey(rawContact)
    return normalized == PROVIDER_EMAIL ||
      normalized == TECHNICIAN_PHONE_RAW_DISPLAY ||
      normalized == SHOP_PHONE_SECONDARY_DISPLAY
  }

  fun isAuthorizedProviderContact(rawContact: String): Boolean =
    isPrimaryProviderContact(rawContact)

  fun resolveTechnicianName(rawName: String, isBengali: Boolean): String {
    val trimmed = rawName.trim()
    val defaultName = if (isBengali) TECHNICIAN_NAME_BN else TECHNICIAN_NAME_EN
    return if (
      trimmed.isBlank() ||
      trimmed == "Parvez Ahmed" ||
      trimmed == "Md. Parvez Ahmed" ||
      trimmed == "মোঃ পারভেজ আহমেদ" ||
      trimmed == TECHNICIAN_NAME_EN ||
      trimmed == TECHNICIAN_NAME_BN
    ) {
      defaultName
    } else {
      trimmed
    }
  }

  fun resolveTechnicianPhone(rawPhone: String): String {
    val trimmed = rawPhone.trim()
    return if (trimmed.isBlank() || trimmed == "+8801711000000") TECHNICIAN_PHONE else trimmed
  }

  fun toWhatsAppDigits(phone: String): String {
    val digits = resolveTechnicianPhone(phone).filter { it.isDigit() }
    return when {
      digits.startsWith("880") -> digits
      digits.startsWith("0") && digits.length == 11 -> "88$digits"
      digits.isNotEmpty() -> digits
      else -> TECHNICIAN_WHATSAPP_NUMBER
    }
  }

  fun toLocalizedDigits(raw: String, isBengali: Boolean): String {
    if (!isBengali) return raw
    val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    return buildString(raw.length) {
      raw.forEach { ch ->
        if (ch in '0'..'9') append(bnDigits[ch - '0']) else append(ch)
      }
    }
  }

  fun formatBdtRange(minBdt: Long, maxBdt: Long, isBengali: Boolean = false): String {
    val raw = if (minBdt == maxBdt) "৳$minBdt" else "৳$minBdt–৳$maxBdt"
    return toLocalizedDigits(raw, isBengali)
  }

  fun formatExactBdt(amountBdt: Long, isBengali: Boolean = false): String =
    toLocalizedDigits("৳ $amountBdt", isBengali)

  fun buildCustomZone(
    name: String,
    lat: Double = HUB_LAT,
    lng: Double = HUB_LNG,
  ): ServiceZone {
    val cleanName = name.trim().take(60)
    val safeCoords = findBangladeshLocationByHint(cleanName) ?: sanitizeCustomerLocation(lat, lng, cleanName)
    return ServiceZone(
      id = "custom_$cleanName",
      titleEn = cleanName,
      titleBn = cleanName,
      etaEn = "35–60 mins",
      etaBn = "৩৫-৬০ মিনিটে",
      etaMinutes = 45L,
      lat = safeCoords.first,
      lng = safeCoords.second,
      isCustom = true,
    )
  }

  private val bangladeshPlaceCoords: List<Pair<List<String>, Pair<Double, Double>>> = listOf(
    // Dhaka & Metro neighborhoods
    listOf("বনশ্রী", "banasree", "bansree") to (23.7619 to 90.4357),
    listOf("আফতাবনগর", "aftabnagar") to (23.7676 to 90.4436),
    listOf("নিকুঞ্জ", "nikunja", "nikunjo") to (23.8315 to 90.4178),
    listOf("পল্লবী", "pallabi") to (23.8266 to 90.3652),
    listOf("শ্যামলী", "shyamoli") to (23.7718 to 90.3635),
    listOf("আদাবর", "adabor") to (23.7712 to 90.3547),
    listOf("বসিলা", "bosila", "basila") to (23.7445 to 90.3441),
    listOf("লক্ষ্মীবাজার", "laxmibazar", "lakshmi bazar") to (23.7086 to 90.4146),
    listOf("কামরাঙ্গীরচর", "kamrangirchar") to (23.7136 to 90.3712),
    listOf("দক্ষিণখান", "dakshinkhan") to (23.8758 to 90.4285),
    listOf("উত্তরখান", "uttarkhan") to (23.8886 to 90.4452),
    listOf("তুরাগ", "turag") to (23.8825 to 90.3735),
    listOf("ক্যান্টনমেন্ট", "cantonment", "dhaka cantonment") to (23.8165 to 90.3985),
    listOf("আগারগাঁও", "agargaon") to (23.7785 to 90.3788),
    listOf("কলাবাগান", "kalabagan") to (23.7484 to 90.3822),
    listOf("গ্রীন রোড", "green road") to (23.7478 to 90.3865),
    listOf("নিউ মার্কেট", "new market") to (23.7336 to 90.3837),
    listOf("শাহবাগ", "shahbag", "shahbagh") to (23.7389 to 90.3958),
    listOf("রমনা", "ramna") to (23.7376 to 90.4024),
    listOf("মগবাজার", "moghbazar", "mogbazar") to (23.7495 to 90.4036),
    listOf("এস্কাটন", "eskaton") to (23.7458 to 90.4005),
    listOf("শান্তিনগর", "shantinagar") to (23.7385 to 90.4126),
    listOf("কাকরাইল", "kakrail") to (23.7362 to 90.4085),
    listOf("সিদ্ধেশ্বরী", "siddheshwari") to (23.7429 to 90.4112),
    listOf("বাংলামোটর", "banglamotor") to (23.7460 to 90.3941),
    listOf("কারওয়ান বাজার", "karwan bazar", "kawran bazar") to (23.7511 to 90.3932),
    listOf("মহাখালী", "mohakhali") to (23.7776 to 90.4054),
    listOf("সাতারকুল", "satarkul") to (23.7885 to 90.4532),
    listOf("বেরাইদ", "beraid") to (23.7978 to 90.4655),
    listOf("ঢাকা", "dhaka") to (23.8103 to 90.4125),

    // All 64 Districts of Bangladesh (Bengali & English)
    listOf("চট্টগ্রাম", "chattogram", "chittagong", "ctg") to (22.3569 to 91.7832),
    listOf("কক্সবাজার", "cox's bazar", "coxs bazar", "coxsbazar") to (21.4272 to 92.0058),
    listOf("কুমিল্লা", "cumilla", "comilla") to (23.4607 to 91.1809),
    listOf("ব্রাহ্মণবাড়িয়া", "ব্রাহ্মণবাড়িয়া", "brahmanbaria", "b-baria") to (23.9571 to 91.1119),
    listOf("চাঁদপুর", "chandpur") to (23.2333 to 90.6713),
    listOf("ফেনী", "feni") to (23.0159 to 91.3976),
    listOf("নোয়াখালী", "নোয়াখালী", "noakhali") to (22.8696 to 91.0994),
    listOf("লক্ষ্মীপুর", "lakshmipur", "laxmipur") to (22.9425 to 90.8412),
    listOf("রাঙ্গামাটি", "রাঙামাটি", "rangamati") to (22.6533 to 92.1753),
    listOf("বান্দরবান", "bandarban") to (22.1953 to 92.2184),
    listOf("খাগড়াছড়ি", "খাগড়াছড়ি", "khagrachari", "khagrachhari") to (23.1193 to 91.9847),
    listOf("সিলেট", "sylhet") to (24.8949 to 91.8687),
    listOf("মৌলভীবাজার", "moulvibazar", "maulvibazar") to (24.4829 to 91.7774),
    listOf("হবিগঞ্জ", "habiganj") to (24.3749 to 91.4155),
    listOf("সুনামগঞ্জ", "sunamganj") to (25.0658 to 91.3950),
    listOf("রাজশাহী", "rajshahi") to (24.3745 to 88.6042),
    listOf("বগুড়া", "বগুড়া", "bogura", "bogra") to (24.8465 to 89.3773),
    listOf("পাবনা", "pabna") to (24.0064 to 89.2372),
    listOf("সিরাজগঞ্জ", "sirajganj") to (24.4534 to 89.7007),
    listOf("নাটোর", "natore") to (24.4206 to 89.0003),
    listOf("নওগাঁ", "naogaon") to (24.7936 to 88.9318),
    listOf("চাঁপাইনবাবগঞ্জ", "chapainawabganj", "nawabganj") to (24.5965 to 88.2775),
    listOf("জয়পুরহাট", "জয়পুরহাট", "joypurhat") to (25.0968 to 89.0227),
    listOf("খুলনা", "khulna") to (22.8456 to 89.5403),
    listOf("যশোর", "jashore", "jessore") to (23.1634 to 89.2182),
    listOf("সাতক্ষীরা", "satkhira") to (22.7185 to 89.0705),
    listOf("বাগেরহাট", "bagerhat") to (22.6516 to 89.7859),
    listOf("নড়াইল", "নড়াইল", "narail") to (23.1725 to 89.5127),
    listOf("মাগুরা", "magura") to (23.4873 to 89.4199),
    listOf("ঝিনাইদহ", "jhenaidah") to (23.5448 to 89.1539),
    listOf("কুষ্টিয়া", "কুষ্টিয়া", "kushtia") to (23.9013 to 89.1205),
    listOf("চুয়াডাঙ্গা", "চুয়াডাঙ্গা", "chuadanga") to (23.6402 to 88.8418),
    listOf("মেহেরপুর", "meherpur") to (23.7622 to 88.6318),
    listOf("বরিশাল", "barishal", "barisal") to (22.7010 to 90.3535),
    listOf("পটুয়াখালী", "পটুয়াখালী", "patuakhali") to (22.3596 to 90.3299),
    listOf("ভোলা", "bhola") to (22.6859 to 90.6482),
    listOf("পিরোজপুর", "pirojpur") to (22.5841 to 89.9720),
    listOf("ঝালকাঠি", "jhalokathi", "jhalakathi") to (22.6406 to 90.1987),
    listOf("বরগুনা", "barguna") to (22.1592 to 90.1255),
    listOf("রংপুর", "rangpur") to (25.7439 to 89.2752),
    listOf("দিনাজপুর", "dinajpur") to (25.6217 to 88.6355),
    listOf("ঠাকুরগাঁও", "thakurgaon") to (26.0337 to 88.4617),
    listOf("পঞ্চগড়", "পঞ্চগড়", "panchagarh") to (26.3411 to 88.5542),
    listOf("নীলফামারী", "nilphamari") to (25.9318 to 88.8560),
    listOf("লালমনিরহাট", "lalmonirhat") to (25.9923 to 89.2847),
    listOf("কুড়িগ্রাম", "কুড়িগ্রাম", "kurigram") to (25.8054 to 89.6362),
    listOf("গাইবান্ধা", "gaibandha") to (25.3288 to 89.5281),
    listOf("ময়মনসিংহ", "ময়মনসিংহ", "mymensingh") to (24.7471 to 90.4203),
    listOf("জামালপুর", "jamalpur") to (24.9375 to 89.9378),
    listOf("শেরপুর", "sherpur") to (25.0205 to 90.0153),
    listOf("নেত্রকোণা", "নেত্রকোনা", "netrokona") to (24.8709 to 90.7279),
    listOf("নরসিংদী", "narsingdi") to (23.9322 to 90.7154),
    listOf("টাঙ্গাইল", "tangail") to (24.2513 to 89.9167),
    listOf("কিশোরগঞ্জ", "kishoreganj") to (24.4449 to 90.7766),
    listOf("মানিকগঞ্জ", "manikganj") to (23.8644 to 90.0047),
    listOf("মুন্সীগঞ্জ", "মুন্সিগঞ্জ", "munshiganj") to (23.5422 to 90.5305),
    listOf("ফরিদপুর", "faridpur") to (23.6071 to 89.8429),
    listOf("গোপালগঞ্জ", "gopalganj") to (23.0051 to 89.8267),
    listOf("মাদারীপুর", "madaripur") to (23.1641 to 90.1897),
    listOf("শরীয়তপুর", "শরীয়তপুর", "shariatpur") to (23.2423 to 90.4348),
    listOf("রাজবাড়ী", "রাজবাড়ী", "rajbari") to (23.7574 to 89.6445),
    listOf("নারায়ণগঞ্জ", "নারায়ণগঞ্জ", "narayanganj") to (23.6238 to 90.5000),
    listOf("গাজীপুর", "gazipur") to (23.9999 to 90.4203),
    listOf("সাভার", "savar") to (23.8583 to 90.2667),
    listOf("কেরানীগঞ্জ", "keraniganj") to (23.6948 to 90.3510),
    listOf("ভৈরব", "bhairab") to (24.0524 to 90.9764),
    listOf("শ্রীমঙ্গল", "sreemangal") to (24.3065 to 91.7296),
  )

  val dhakaZones: List<ServiceZone> = listOf(
    ServiceZone(
      id = "gulshan_banani",
      titleEn = "Gulshan / Banani",
      titleBn = "গুলশান / বনানী",
      etaEn = "30–45 mins",
      etaBn = "৩০-৪৫ মিনিটে",
      etaMinutes = 35L,
      lat = 23.7925,
      lng = 90.4078,
    ),
    ServiceZone(
      id = "badda_rampura",
      titleEn = "Badda / Rampura",
      titleBn = "বাড্ডা / রামপুরা",
      etaEn = "20–35 mins",
      etaBn = "২০-৩৫ মিনিটে",
      etaMinutes = 25L,
      lat = 23.7805,
      lng = 90.4267,
    ),
    ServiceZone(
      id = "bashundhara_baridhara",
      titleEn = "Bashundhara / Baridhara",
      titleBn = "বসুন্ধরা / বারিধারা",
      etaEn = "25–40 mins",
      etaBn = "২৫-৪০ মিনিটে",
      etaMinutes = 30L,
      lat = 23.8191,
      lng = 90.4526,
    ),
    ServiceZone(
      id = "khilgaon_malibagh",
      titleEn = "Khilgaon / Malibagh",
      titleBn = "খিলগাঁও / মালিবাগ",
      etaEn = "25–40 mins",
      etaBn = "২৫-৪০ মিনিটে",
      etaMinutes = 30L,
      lat = 23.7510,
      lng = 90.4220,
    ),
    ServiceZone(
      id = "mirpur",
      titleEn = "Mirpur",
      titleBn = "মিরপুর",
      etaEn = "35–50 mins",
      etaBn = "৩৫-৫০ মিনিটে",
      etaMinutes = 40L,
      lat = 23.8041,
      lng = 90.3667,
    ),
    ServiceZone(
      id = "uttara",
      titleEn = "Uttara",
      titleBn = "উত্তরা",
      etaEn = "40–60 mins",
      etaBn = "৪০-৬০ মিনিটে",
      etaMinutes = 45L,
      lat = 23.8759,
      lng = 90.3795,
    ),
    ServiceZone(
      id = "dhanmondi",
      titleEn = "Dhanmondi",
      titleBn = "ধানমন্ডি",
      etaEn = "30–45 mins",
      etaBn = "৩০-৪৫ মিনিটে",
      etaMinutes = 35L,
      lat = 23.7461,
      lng = 90.3742,
    ),
    ServiceZone(
      id = "mohammadpur",
      titleEn = "Mohammadpur",
      titleBn = "মোহাম্মদপুর",
      etaEn = "35–50 mins",
      etaBn = "৩৫-৫০ মিনিটে",
      etaMinutes = 40L,
      lat = 23.7662,
      lng = 90.3589,
    ),
    ServiceZone(
      id = "farmgate_tejgaon",
      titleEn = "Farmgate / Tejgaon",
      titleBn = "ফার্মগেট / তেজগাঁও",
      etaEn = "25–40 mins",
      etaBn = "২৫-৪০ মিনিটে",
      etaMinutes = 30L,
      lat = 23.7572,
      lng = 90.3897,
    ),
    ServiceZone(
      id = "motijheel_paltan",
      titleEn = "Motijheel / Paltan",
      titleBn = "মতিঝিল / পল্টন",
      etaEn = "35–50 mins",
      etaBn = "৩৫-৫০ মিনিটে",
      etaMinutes = 40L,
      lat = 23.7330,
      lng = 90.4172,
    ),
    ServiceZone(
      id = "old_dhaka_wari",
      titleEn = "Old Dhaka / Wari",
      titleBn = "পুরান ঢাকা / ওয়ারী",
      etaEn = "40–55 mins",
      etaBn = "৪০-৫৫ মিনিটে",
      etaMinutes = 45L,
      lat = 23.7176,
      lng = 90.4192,
    ),
    ServiceZone(
      id = "jatrabari_demra",
      titleEn = "Jatrabari / Demra",
      titleBn = "যাত্রাবাড়ী / ডেমরা",
      etaEn = "40–60 mins",
      etaBn = "৪০-৬০ মিনিটে",
      etaMinutes = 50L,
      lat = 23.7104,
      lng = 90.4349,
    ),
    ServiceZone(
      id = "savar_ashulia",
      titleEn = "Savar / Ashulia",
      titleBn = "সাভার / আশুলিয়া",
      etaEn = "60–90 mins",
      etaBn = "৬০-৯০ মিনিটে",
      etaMinutes = 70L,
      lat = 23.8583,
      lng = 90.2667,
    ),
    ServiceZone(
      id = "gazipur_tongi",
      titleEn = "Gazipur / Tongi",
      titleBn = "গাজীপুর / টঙ্গী",
      etaEn = "50–75 mins",
      etaBn = "৫০-৭৫ মিনিটে",
      etaMinutes = 60L,
      lat = 23.8979,
      lng = 90.4023,
    ),
    ServiceZone(
      id = "narayanganj",
      titleEn = "Narayanganj",
      titleBn = "নারায়ণগঞ্জ",
      etaEn = "55–80 mins",
      etaBn = "৫৫-৮০ মিনিটে",
      etaMinutes = 65L,
      lat = 23.6238,
      lng = 90.5000,
    ),
    ServiceZone(
      id = "keraniganj",
      titleEn = "Keraniganj",
      titleBn = "কেরানীগঞ্জ",
      etaEn = "45–70 mins",
      etaBn = "৪৫-৭০ মিনিটে",
      etaMinutes = 55L,
      lat = 23.6948,
      lng = 90.3514,
    ),
  )

  val services: List<ServiceCatalogItem> = listOf(
    ServiceCatalogItem(
      id = "checkup_diagnosis",
      category = ServiceCategory.COOLING,
      titleEn = "Fridge Issue Checkup",
      titleBn = "ফ্রিজ সমস্যা চেকআপ",
      symptomEn = "Full physical inspection & fault diagnosis at your doorstep",
      symptomBn = "সম্পূর্ণ ফ্রিজ পরীক্ষা ও সমস্যার কারণ নির্ণয় (রিপেয়ার করালে চার্জ সমন্বয়)",
      estimatedMinBdt = 350,
      estimatedMaxBdt = 350,
      durationMinutes = 30,
      durationLabelEn = "30 mins",
      durationLabelBn = "৩০ মিনিট",
      warrantyDays = 7,
      warrantyLabelEn = "1 week",
      warrantyLabelBn = "১ সপ্তাহ",
    ),
    ServiceCatalogItem(
      id = "not_cooling",
      category = ServiceCategory.COOLING,
      titleEn = "Cooling Issue Diagnosis & Fix",
      titleBn = "ফ্রিজ ঠাণ্ডা না হওয়া সমাধান",
      symptomEn = "Freezer or fresh food chamber stays warm or cools unevenly",
      symptomBn = "ডিপ বা নরমাল চেম্বারে পর্যাপ্ত ঠাণ্ডা না হওয়া বা খাবার নষ্ট হওয়া",
      estimatedMinBdt = 1000,
      estimatedMaxBdt = 1500,
      durationMinutes = 60,
      durationLabelEn = "1 hr",
      durationLabelBn = "১ ঘণ্টা",
      warrantyDays = 7,
      warrantyLabelEn = "1 week",
      warrantyLabelBn = "১ সপ্তাহ",
    ),
    ServiceCatalogItem(
      id = "gas_refill",
      category = ServiceCategory.COMPRESSOR,
      titleEn = "Refrigerant Gas Refill (R600a / R134a)",
      titleBn = "ফ্রিজের গ্যাস রিফিল ও লিক চেক",
      symptomEn = "Compressor runs continuously but zero frost or cooling inside",
      symptomBn = "কম্প্রেসার চললেও ভেতরে বরফ না জমা বা লিকেজ থেকে গ্যাস শেষ হওয়া",
      estimatedMinBdt = 3500,
      estimatedMaxBdt = 4500,
      durationMinutes = 270,
      durationLabelEn = "4–5 hrs",
      durationLabelBn = "৪–৫ ঘণ্টা",
      warrantyDays = 7,
      warrantyLabelEn = "1 week",
      warrantyLabelBn = "১ সপ্তাহ",
    ),
    ServiceCatalogItem(
      id = "compressor_repair",
      category = ServiceCategory.COMPRESSOR,
      titleEn = "Compressor & Relay Overload Repair",
      titleBn = "কম্প্রেসার ও রিলে-ওভারলোড মেরামত",
      symptomEn = "Clicking sound, tripping breaker, or compressor not starting",
      symptomBn = "ক্লিক শব্দ করে বন্ধ হয়ে যাওয়া বা কম্প্রেসার চালু না হওয়া",
      estimatedMinBdt = 1800,
      estimatedMaxBdt = 5500,
      durationMinutes = 60,
      durationLabelEn = "1 hr",
      durationLabelBn = "১ ঘণ্টা",
      warrantyDays = 7,
      warrantyLabelEn = "1 week",
      warrantyLabelBn = "১ সপ্তাহ",
    ),
    ServiceCatalogItem(
      id = "thermostat_pcb",
      category = ServiceCategory.ELECTRICAL,
      titleEn = "Thermostat, Sensor & Inverter PCB",
      titleBn = "থার্মোস্ট্যাট, সেন্সর ও সার্কিট রিপেয়ার",
      symptomEn = "Over-freezing, display error codes, or erratic temperature control",
      symptomBn = "অতিরিক্ত বরফ জমা, ডিসপ্লে এরর বা অটো-কাট না হওয়া",
      estimatedMinBdt = 2000,
      estimatedMaxBdt = 5000,
      durationMinutes = 110,
      durationLabelEn = "1 hr 50 mins",
      durationLabelBn = "১ ঘণ্টা ৫০ মিনিট",
      warrantyDays = 7,
      warrantyLabelEn = "1 week",
      warrantyLabelBn = "১ সপ্তাহ",
    ),
    ServiceCatalogItem(
      id = "water_leakage",
      category = ServiceCategory.COOLING,
      titleEn = "Drain Block & Water Leakage Fix",
      titleBn = "ড্রেইন ব্লক ও পানি পড়া সমাধান",
      symptomEn = "Water pooling beneath crisper drawer or leaking onto floor",
      symptomBn = "ফ্রিজের ভেতরে বা নিচে মেঝেতে পানি জমে যাওয়া",
      estimatedMinBdt = 1000,
      estimatedMaxBdt = 1500,
      durationMinutes = 110,
      durationLabelEn = "1 hr 50 mins",
      durationLabelBn = "১ ঘণ্টা ৫০ মিনিট",
      warrantyDays = 7,
      warrantyLabelEn = "1 week",
      warrantyLabelBn = "১ সপ্তাহ",
    ),
    ServiceCatalogItem(
      id = "door_gasket",
      category = ServiceCategory.BODY,
      titleEn = "Door Gasket & Seal Replacement",
      titleBn = "ডোর রাবার (গ্যাসকেট) পরিবর্তন",
      symptomEn = "Door not sealing tightly, condensation around frame, power waste",
      symptomBn = "দরজা ঠিকমতো বন্ধ না হওয়া, ঘাম জমা বা ঠাণ্ডা বের হয়ে যাওয়া",
      estimatedMinBdt = 3000,
      estimatedMaxBdt = 5000,
      durationMinutes = 120,
      durationLabelEn = "2 hrs",
      durationLabelBn = "২ ঘণ্টা",
      warrantyDays = 7,
      warrantyLabelEn = "1 week",
      warrantyLabelBn = "১ সপ্তাহ",
    ),
    ServiceCatalogItem(
      id = "deep_servicing",
      category = ServiceCategory.BODY,
      titleEn = "Full Deep Fridge & Coil Servicing",
      titleBn = "সম্পূর্ণ ফ্রিজ ও কয়েল ক্লিনিং সার্ভিসিং",
      symptomEn = "Bad odor, noisy fan, dusty condenser coils, or heavy frost buildup",
      symptomBn = "দুর্গন্ধ, ফ্যানের শব্দ, কয়েলে ময়লা বা অতিরিক্ত বরফ জমা পরিষ্কার",
      estimatedMinBdt = 1000,
      estimatedMaxBdt = 1500,
      durationMinutes = 170,
      durationLabelEn = "2 hrs 50 mins",
      durationLabelBn = "২ ঘণ্টা ৫০ মিনিট",
      warrantyDays = 7,
      warrantyLabelEn = "1 week",
      warrantyLabelBn = "১ সপ্তাহ",
    ),
  )
}
