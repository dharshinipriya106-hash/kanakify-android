package com.example.voice

import com.example.data.Customer
import com.example.data.Driver
import com.example.data.Supplier
import com.example.data.Vehicle
import com.example.domain.DateUtil
import com.example.domain.ExpenseCategory
import com.example.domain.JobType
import com.example.domain.Money
import com.example.domain.PartyType
import com.example.domain.PaymentMode
import com.example.domain.Qty
import com.example.domain.VehicleCategory
import java.util.Locale

enum class VoiceDraftKind {
    EXPENSE,
    PAYMENT,
    TRAVEL,
    MATERIAL
}

data class VoiceDraft(
    val kind: VoiceDraftKind,
    val rawTranscript: String,
    val dateIso: String?,
    val amountPaise: Long?,
    val paymentMode: PaymentMode = PaymentMode.CASH,
    // Expense
    val expenseCategory: ExpenseCategory? = null,
    // Travel
    val vehicleCategory: VehicleCategory? = null,
    val pickupLocation: String? = null,
    val destination: String? = null,
    // Material
    val materialName: String? = null,
    val quantityMilli: Long? = null,
    val unit: String = "Load",
    // Payment
    val partyType: PartyType = PartyType.CUSTOMER,
    // Resolved DB entities (null if missing or ambiguous — NEVER invented)
    val matchedVehicle: Vehicle? = null,
    val ambiguousVehicles: List<Vehicle> = emptyList(),
    val matchedDriver: Driver? = null,
    val ambiguousDrivers: List<Driver> = emptyList(),
    val matchedCustomer: Customer? = null,
    val ambiguousCustomers: List<Customer> = emptyList(),
    val matchedSupplier: Supplier? = null,
    val ambiguousSuppliers: List<Supplier> = emptyList(),
    val rawEntityHint: String? = null,
    val rawVehicleHint: String? = null,
    val notes: String = ""
) {
    /**
     * Explicit list of missing or ambiguous fields the owner must complete before saving.
     * Nothing is invented or auto-saved.
     */
    fun missingFields(tamil: Boolean): List<String> {
        val list = mutableListOf<String>()
        if (dateIso.isNullOrBlank()) list.add(if (tamil) "தேதி" else "Date")
        if (amountPaise == null || amountPaise <= 0L) list.add(if (tamil) "தொகை (₹)" else "Amount (₹)")
        when (kind) {
            VoiceDraftKind.EXPENSE -> {
                if (expenseCategory == null) list.add(if (tamil) "செலவு வகை" else "Expense category")
                if (ambiguousVehicles.isNotEmpty()) list.add(if (tamil) "வாகனம் தேர்வு (பல பொருத்தம்)" else "Select vehicle (multiple matches)")
            }
            VoiceDraftKind.PAYMENT -> {
                if (partyType == PartyType.CUSTOMER) {
                    if (ambiguousCustomers.isNotEmpty()) {
                        list.add(if (tamil) "வாடிக்கையாளர் தேர்வு (பல பொருத்தம்)" else "Select customer (multiple matches)")
                    } else if (matchedCustomer == null) {
                        list.add(if (tamil) "வாடிக்கையாளர்" else "Customer")
                    }
                } else {
                    if (ambiguousSuppliers.isNotEmpty()) {
                        list.add(if (tamil) "சப்ளையர் தேர்வு (பல பொருத்தம்)" else "Select supplier (multiple matches)")
                    } else if (matchedSupplier == null) {
                        list.add(if (tamil) "சப்ளையர்" else "Supplier")
                    }
                }
            }
            VoiceDraftKind.TRAVEL -> {
                if (pickupLocation.isNullOrBlank()) list.add(if (tamil) "புறப்படும் இடம்" else "Pickup location")
                if (destination.isNullOrBlank()) list.add(if (tamil) "செல்லும் இடம்" else "Destination")
                if (ambiguousCustomers.isNotEmpty()) {
                    list.add(if (tamil) "வாடிக்கையாளர் தேர்வு (பல பொருத்தம்)" else "Select customer (multiple matches)")
                } else if (matchedCustomer == null) {
                    list.add(if (tamil) "வாடிக்கையாளர்" else "Customer")
                }
                if (ambiguousVehicles.isNotEmpty()) {
                    list.add(if (tamil) "வாகனம் தேர்வு (பல பொருத்தம்)" else "Select vehicle (multiple matches)")
                }
                if (ambiguousDrivers.isNotEmpty()) {
                    list.add(if (tamil) "ஓட்டுநர் தேர்வு (பல பொருத்தம்)" else "Select driver (multiple matches)")
                }
            }
            VoiceDraftKind.MATERIAL -> {
                if (materialName.isNullOrBlank()) list.add(if (tamil) "பொருள் பெயர்" else "Material name")
                if (quantityMilli == null || quantityMilli <= 0L) list.add(if (tamil) "அளவு" else "Quantity")
                if (destination.isNullOrBlank()) list.add(if (tamil) "இறக்கும் இடம்" else "Destination site")
                if (ambiguousCustomers.isNotEmpty()) {
                    list.add(if (tamil) "வாடிக்கையாளர் தேர்வு (பல பொருத்தம்)" else "Select customer (multiple matches)")
                } else if (matchedCustomer == null) {
                    list.add(if (tamil) "வாடிக்கையாளர்" else "Customer")
                }
                if (ambiguousSuppliers.isNotEmpty()) {
                    list.add(if (tamil) "சப்ளையர் தேர்வு (பல பொருத்தம்)" else "Select supplier (multiple matches)")
                }
            }
        }
        return list
    }

    val isReadyToSave: Boolean
        get() = missingFields(tamil = false).isEmpty()

    fun summaryText(tamil: Boolean): String {
        val amt = amountPaise?.let { Money.formatInr(it, compactZeroPaise = true) } ?: (if (tamil) "தொகை இல்லை" else "No amount")
        val dt = dateIso?.let { DateUtil.shortDate(it) } ?: (if (tamil) "தேதி இல்லை" else "No date")
        return when (kind) {
            VoiceDraftKind.EXPENSE -> {
                val cat = expenseCategory?.let { if (tamil) it.labelTa else it.labelEn } ?: if (tamil) "செலவு" else "Expense"
                val veh = matchedVehicle?.regNumber?.let { " · $it" } ?: ""
                if (tamil) "$dt அன்று $cat செலவு $amt$veh." else "$cat expense of $amt on $dt$veh."
            }
            VoiceDraftKind.PAYMENT -> {
                val party = if (partyType == PartyType.CUSTOMER) matchedCustomer?.name else matchedSupplier?.name
                val partyLabel = party ?: rawEntityHint ?: if (tamil) "கணக்கு" else "Party"
                if (tamil) {
                    if (partyType == PartyType.CUSTOMER) "$dt அன்று $partyLabel $amt கொடுத்தார்."
                    else "$dt அன்று $partyLabel-க்கு $amt செலுத்தப்பட்டது."
                } else {
                    if (partyType == PartyType.CUSTOMER) "Received $amt from $partyLabel on $dt."
                    else "Paid $amt to $partyLabel on $dt."
                }
            }
            VoiceDraftKind.TRAVEL -> {
                val route = "${pickupLocation.orEmpty()} → ${destination.orEmpty()}"
                val veh = matchedVehicle?.regNumber ?: vehicleCategory?.let { if (tamil) it.labelTa else it.labelEn } ?: ""
                if (tamil) "$dt பயணம்: $route, கட்டணம் $amt. $veh"
                else "Travel on $dt: $route, fare $amt. $veh".trim()
            }
            VoiceDraftKind.MATERIAL -> {
                val qty = quantityMilli?.let { "${Qty.format(it)} $unit" } ?: ""
                val mat = materialName.orEmpty()
                if (tamil) "$dt பொருள் சப்ளை: $qty $mat, தொகை $amt."
                else "Material load on $dt: $qty $mat, total $amt."
            }
        }
    }
}

/**
 * Deterministic, offline, zero-hallucination voice/text parser for Tamil, Tanglish, and English.
 * Never invents missing customers, vehicles, dates, or amounts; flags ambiguities for owner choice.
 */
object VoiceEntryParser {

    private val regNumberRegex = Regex("""\b([A-Za-z]{2})\s*-?\s*(\d{1,2})\s*-?\s*([A-Za-z]{1,2})\s*-?\s*(\d{4})\b""")
    private val isoDateRegex = Regex("""\b(20\d{2}-\d{2}-\d{2})\b""")
    private val slashDateRegex = Regex("""\b(\d{1,2})[/-](\d{1,2})(?:[/-](20\d{2}|\d{2}))?\b""")

    private val amountWithCurrencyRegex = Regex(
        """(?:₹|rs\.?|inr|rupees?|ரூபாய்|ரூ\.?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:₹|rs\.?|inr|rupees?|ரூபாய்|ரூ\.?|/-)""",
        RegexOption.IGNORE_CASE
    )
    private val plainNumberRegex = Regex("""\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""")
    private val qtyUnitRegex = Regex(
        """\b([0-9]+(?:\.[0-9]+)?)\s*(loads?|லோடு|units?|யூனிட்|tons?|tonnes?|டன்|brass|பிராஸ்|trips?|டிரிப்|bags?|மூட்டை|cft)\b""",
        RegexOption.IGNORE_CASE
    )

    private val routeEnRegex = Regex(
        """\b(?:from\s+)?([\p{L}]+(?:\s+[\p{L}]+)?)\s+(?:to|->|→)\s+([\p{L}]+(?:\s+[\p{L}]+)?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val routeTaRegex = Regex(
        """([\p{L}]+)\s+(?:இருந்து|முதல்)\s+([\p{L}]+)\s+(?:வரை|க்கு)"""
    )

    fun parse(
        rawTranscript: String,
        vehicles: List<Vehicle>,
        drivers: List<Driver>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        todayIso: String = DateUtil.todayIso()
    ): VoiceDraft {
        val text = rawTranscript.trim()
        val lower = text.lowercase(Locale.ROOT)
        val activeVehicles = vehicles.filter { !it.isArchived }
        val activeDrivers = drivers.filter { !it.isArchived }
        val activeCustomers = customers.filter { !it.isArchived }
        val activeSuppliers = suppliers.filter { !it.isArchived }

        val dateIso = extractDate(text, lower, todayIso)
        val paymentMode = extractPaymentMode(lower)
        val vehicleMatch = extractVehicle(text, activeVehicles)
        val vehicleCategory = extractVehicleCategory(lower)
        val expCategory = extractExpenseCategory(lower)
        val materialName = extractMaterialName(lower)
        val qtyAndUnit = extractQuantityAndUnit(text)

        val isPayment = matchesAny(
            lower,
            listOf(
                "கொடுத்தார்", "கொடுத்தார்கள்", "செலுத்தினார்", "பெறப்பட்டது", "வரவு",
                "கொடுத்தேன்", "செலுத்தினேன்", "கட்டினேன்",
                "paid", "received", "advance", "settlement", "koduthar", "koduthen", "kattinen", "payment"
            )
        )
        val isSupplierPayment = matchesAny(
            lower,
            listOf("சப்ளையர்", "supplier", "கொடுத்தேன்", "செலுத்தினேன்", "கட்டினேன்", "paid to", "koduthen", "kattinen")
        )
        val isTravelKeyword = matchesAny(
            lower,
            listOf(
                "பயணம்", "டிராவல்", "வண்டி", "வேன்", "பஸ்", "கார்", "டிரிப்",
                "trip", "travel", "van", "bus", "car", "pickup", "booking", "tour"
            )
        ) || routeEnRegex.containsMatchIn(text) || routeTaRegex.containsMatchIn(text)

        val isMaterialKeyword = materialName != null || matchesAny(
            lower,
            listOf("லோடு", "சப்ளை", "load", "supply", "material", "tipper", "டிப்பர்", "டிராக்டர்", "tractor")
        )

        val kind = when {
            isPayment && expCategory == null -> VoiceDraftKind.PAYMENT
            expCategory != null && !isMaterialKeyword -> VoiceDraftKind.EXPENSE
            isMaterialKeyword && !isPayment -> VoiceDraftKind.MATERIAL
            isTravelKeyword -> VoiceDraftKind.TRAVEL
            expCategory != null -> VoiceDraftKind.EXPENSE
            else -> VoiceDraftKind.EXPENSE
        }

        // Remove registration numbers & dates before extracting rupee amount so "TN 72 AB 1234" never becomes ₹1,234!
        val textWithoutRegAndDate = text
            .replace(regNumberRegex, " ")
            .replace(isoDateRegex, " ")
            .replace(slashDateRegex, " ")
            .let { if (kind == VoiceDraftKind.MATERIAL) it.replace(qtyUnitRegex, " ") else it }

        val amountPaise = extractAmountPaise(textWithoutRegAndDate)

        // Match customer / supplier / driver strictly against real DB records
        val customerMatches = findMatchingCustomers(text, lower, activeCustomers)
        val supplierMatches = findMatchingSuppliers(text, lower, activeSuppliers)
        val driverMatches = findMatchingDrivers(text, lower, activeDrivers)

        var pickup: String? = null
        var destination: String? = null
        if (kind == VoiceDraftKind.TRAVEL) {
            val route = extractRoute(text, lower)
            pickup = route?.first
            destination = route?.second
        } else if (kind == VoiceDraftKind.MATERIAL) {
            val toMatch = Regex("""\bto\s+([\p{L}]+(?:\s+[\p{L}]+)?)\b""", RegexOption.IGNORE_CASE).find(text)
            if (toMatch != null) {
                destination = cleanPlace(toMatch.groupValues[1])
            } else {
                val taDest = Regex("""([\p{L}]+)-(?:க்கு|இல்)|([\p{L}]+)\s+(?:சைட்|site)""").find(text)
                if (taDest != null) {
                    destination = (taDest.groupValues[1].ifBlank { taDest.groupValues[2] }).takeIf { it.isNotBlank() }
                }
            }
        }

        // Heuristic hint if no DB customer matched (for display only — NEVER creates a DB record automatically)
        val entityHint = if (kind == VoiceDraftKind.PAYMENT && customerMatches.isEmpty() && supplierMatches.isEmpty()) {
            extractEntityHint(text, lower)
        } else null

        val partyType = if (kind == VoiceDraftKind.PAYMENT && isSupplierPayment) {
            if (supplierMatches.isNotEmpty() || customerMatches.isEmpty()) PartyType.SUPPLIER else PartyType.CUSTOMER
        } else {
            PartyType.CUSTOMER
        }

        return VoiceDraft(
            kind = kind,
            rawTranscript = text,
            dateIso = dateIso,
            amountPaise = amountPaise,
            paymentMode = paymentMode,
            expenseCategory = if (kind == VoiceDraftKind.EXPENSE) expCategory else null,
            vehicleCategory = if (kind == VoiceDraftKind.TRAVEL) (vehicleCategory ?: vehicleMatch.first?.category?.let {
                runCatching { VehicleCategory.valueOf(it) }.getOrNull()
            }) else null,
            pickupLocation = pickup,
            destination = destination,
            materialName = if (kind == VoiceDraftKind.MATERIAL) materialName else null,
            quantityMilli = if (kind == VoiceDraftKind.MATERIAL) qtyAndUnit?.first else null,
            unit = qtyAndUnit?.second ?: "Load",
            partyType = partyType,
            matchedVehicle = vehicleMatch.first,
            ambiguousVehicles = vehicleMatch.second,
            matchedDriver = driverMatches.singleOrNull(),
            ambiguousDrivers = if (driverMatches.size > 1) driverMatches else emptyList(),
            matchedCustomer = customerMatches.singleOrNull(),
            ambiguousCustomers = if (customerMatches.size > 1) customerMatches else emptyList(),
            matchedSupplier = supplierMatches.singleOrNull(),
            ambiguousSuppliers = if (supplierMatches.size > 1) supplierMatches else emptyList(),
            rawEntityHint = entityHint,
            rawVehicleHint = vehicleMatch.third,
            notes = text
        )
    }

    private fun extractDate(text: String, lower: String, todayIso: String): String? {
        val base = if (DateUtil.isValidIso(todayIso)) todayIso else DateUtil.todayIso()
        val baseYear = base.substring(0, 4).toIntOrNull() ?: 2026
        isoDateRegex.find(text)?.let { m ->
            val iso = m.groupValues[1]
            if (DateUtil.isValidIso(iso)) return iso
        }
        slashDateRegex.find(text)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = m.groupValues[2].toIntOrNull()
            val yrRaw = m.groupValues[3]
            val year = when {
                yrRaw.length == 4 -> yrRaw.toIntOrNull() ?: baseYear
                yrRaw.length == 2 -> 2000 + (yrRaw.toIntOrNull() ?: (baseYear % 100))
                else -> baseYear
            }
            if (day != null && month != null) {
                val candidate = "%04d-%02d-%02d".format(Locale.US, year, month, day)
                if (DateUtil.isValidIso(candidate)) return candidate
            }
        }
        return when {
            matchesAny(lower, listOf("நேற்று", "yesterday", "netru", "nethu")) -> DateUtil.addDays(base, -1)
            matchesAny(lower, listOf("நாளை மறுநாள்", "day after tomorrow")) -> DateUtil.addDays(base, 2)
            matchesAny(lower, listOf("நாளை", "tomorrow", "naalai", "nalai")) -> DateUtil.addDays(base, 1)
            matchesAny(lower, listOf("இன்று", "இன்னிக்கு", "today", "indru", "inru", "inniku")) -> base
            else -> null
        }
    }

    private fun extractAmountPaise(textWithoutRegAndDate: String): Long? {
        val curMatch = amountWithCurrencyRegex.find(textWithoutRegAndDate)
        val rawNum = when {
            curMatch != null -> curMatch.groupValues[1].ifBlank { curMatch.groupValues[2] }
            else -> {
                val numbers = plainNumberRegex.findAll(textWithoutRegAndDate)
                    .mapNotNull { m ->
                        val cleaned = m.groupValues[1].replace(",", "")
                        cleaned.toDoubleOrNull()?.let { m.groupValues[1] to it }
                    }
                    .toList()
                // Choose the most plausible rupee amount (prefer >= 10, largest if multiple)
                numbers.maxByOrNull { it.second }?.first
            }
        } ?: return null
        val paise = Money.parseRupeesToPaise(rawNum.replace(",", ""))
        return paise?.takeIf { it > 0L }
    }

    private fun extractPaymentMode(lower: String): PaymentMode = when {
        matchesAny(lower, listOf("upi", "gpay", "google pay", "phonepe", "paytm", "ஜிபே", "யுபிஐ")) -> PaymentMode.UPI
        matchesAny(lower, listOf("bank", "neft", "imps", "rtgs", "cheque", "வங்கி", "செக்")) -> PaymentMode.BANK
        matchesAny(lower, listOf("cash", "ரொக்கம்", "பணம்", "rokkam")) -> PaymentMode.CASH
        else -> PaymentMode.CASH
    }

    private fun extractExpenseCategory(lower: String): ExpenseCategory? = when {
        matchesAny(lower, listOf("டீசல்", "பெட்ரோல்", "எரிபொருள்", "diesel", "petrol", "fuel")) -> ExpenseCategory.FUEL
        matchesAny(lower, listOf("டோல்", "டோல்கேட்", "toll", "fastag")) -> ExpenseCategory.TOLL
        matchesAny(lower, listOf("பார்க்கிங்", "parking")) -> ExpenseCategory.OTHER
        matchesAny(lower, listOf("பேட்டா", "சம்பளம்", "டிரைவர் செலவு", "bata", "salary", "wages", "driver")) -> ExpenseCategory.DRIVER_BATA
        matchesAny(lower, listOf("டயர்", "tyre", "tire", "puncture", "பஞ்சர்")) -> ExpenseCategory.TYRE
        matchesAny(lower, listOf("சர்வீஸ்", "ஆயில்", "பழுது", "மெயின்டனன்ஸ்", "maintenance", "repair", "service", "oil", "mechanic", "workshop")) -> ExpenseCategory.MAINTENANCE
        matchesAny(lower, listOf("இன்சூரன்ஸ்", "insurance")) -> ExpenseCategory.INSURANCE
        matchesAny(lower, listOf("எஃப்சி", "fc", "fitness")) -> ExpenseCategory.FITNESS
        matchesAny(lower, listOf("அனுமதி", "பெர்மிட்", "வரி", "permit", "tax", "puc")) -> ExpenseCategory.TAX
        matchesAny(lower, listOf("செலவு", "expense", "selavu")) -> ExpenseCategory.OTHER
        else -> null
    }

    private fun extractVehicleCategory(lower: String): VehicleCategory? = when {
        matchesAny(lower, listOf("வேன்", "van", "tempo", "traveller", "innova")) -> VehicleCategory.TOURIST_VAN
        matchesAny(lower, listOf("பஸ்", "bus", "coach")) -> VehicleCategory.BUS
        matchesAny(lower, listOf("கார்", "car", "taxi", "cab", "sedan")) -> VehicleCategory.CAR
        matchesAny(lower, listOf("டிப்பர்", "லாரி", "tipper", "lorry", "truck")) -> VehicleCategory.TIPPER_LORRY
        matchesAny(lower, listOf("டிராக்டர்", "tractor")) -> VehicleCategory.TRACTOR
        else -> null
    }

    private fun extractMaterialName(lower: String): String? = when {
        matchesAny(lower, listOf("எம்-சாண்ட்", "எம் சாண்ட்", "msand", "m-sand", "m sand")) -> "M-Sand"
        matchesAny(lower, listOf("பி-சாண்ட்", "பி சாண்ட்", "psand", "p-sand", "p sand")) -> "P-Sand"
        matchesAny(lower, listOf("ஆற்று மணல்", "மணல்", "sand", "manal")) -> "Sand"
        matchesAny(lower, listOf("ஜல்லி", "jalli", "metal", "aggregate", "20mm", "12mm", "40mm")) -> "Jalli"
        matchesAny(lower, listOf("கல்", "செங்கல்", "brick", "bricks", "stone", "hollow block", "block")) -> "Bricks"
        matchesAny(lower, listOf("சிமெண்ட்", "சிமென்ட்", "cement")) -> "Cement"
        matchesAny(lower, listOf("கிராவல்", "மண்", "gravel", "soil", "red soil")) -> "Gravel"
        else -> null
    }

    private fun extractQuantityAndUnit(text: String): Pair<Long, String>? {
        val m = qtyUnitRegex.find(text) ?: return null
        val qty = Qty.parseToMilli(m.groupValues[1]) ?: return null
        val rawUnit = m.groupValues[2].lowercase(Locale.ROOT)
        val unit = when {
            rawUnit.startsWith("unit") || rawUnit == "யூனிட்" -> "Unit"
            rawUnit.startsWith("ton") || rawUnit == "டன்" -> "Ton"
            rawUnit.startsWith("brass") || rawUnit == "பிராஸ்" -> "Brass"
            rawUnit.startsWith("trip") || rawUnit == "டிரிப்" -> "Trip"
            rawUnit.startsWith("bag") || rawUnit == "மூட்டை" -> "Bag"
            rawUnit == "cft" -> "CFT"
            else -> "Load"
        }
        return qty to unit
    }

    private fun extractRoute(text: String, lower: String): Pair<String, String>? {
        routeEnRegex.find(text)?.let { m ->
            val p = cleanPlace(m.groupValues[1])
            val d = cleanPlace(m.groupValues[2])
            if (p.isNotBlank() && d.isNotBlank()) return p to d
        }
        routeTaRegex.find(text)?.let { m ->
            val p = cleanPlace(m.groupValues[1])
            val d = cleanPlace(m.groupValues[2])
            if (p.isNotBlank() && d.isNotBlank()) return p to d
        }
        // Handle "Madurai to Kanyakumari" cleanly even with prefix words like "tomorrow van"
        val toIdx = lower.indexOf(" to ")
        if (toIdx > 0) {
            val leftTokens = text.substring(0, toIdx).trim().split(Regex("\\s+"))
            val rightTokens = text.substring(toIdx + 4).trim().split(Regex("\\s+"))
            val p = leftTokens.lastOrNull()?.let { cleanPlace(it) }.orEmpty()
            val d = rightTokens.firstOrNull { !it.any(Char::isDigit) }?.let { cleanPlace(it) }.orEmpty()
            if (p.isNotBlank() && d.isNotBlank()) return p to d
        }
        return null
    }

    private fun cleanPlace(raw: String): String {
        val stopWords = setOf(
            "van", "bus", "car", "tipper", "lorry", "tractor", "tomorrow", "today", "yesterday",
            "rs", "inr", "rupees", "fare", "from", "to", "trip", "travel"
        )
        return raw.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() && !it.any(Char::isDigit) && it.lowercase(Locale.ROOT) !in stopWords }
            .joinToString(" ")
            .replace(Regex("[^\\p{L}\\p{M}\\s-]"), "")
            .trim()
    }

    private fun extractVehicle(
        text: String,
        activeVehicles: List<Vehicle>
    ): Triple<Vehicle?, List<Vehicle>, String?> {
        val regMatch = regNumberRegex.find(text)
        if (regMatch != null) {
            val normalized = (
                regMatch.groupValues[1] +
                    regMatch.groupValues[2].padStart(2, '0') +
                    regMatch.groupValues[3] +
                    regMatch.groupValues[4]
                ).uppercase(Locale.ROOT)
            val display = "${regMatch.groupValues[1].uppercase(Locale.ROOT)} ${regMatch.groupValues[2].padStart(2, '0')} ${regMatch.groupValues[3].uppercase(Locale.ROOT)} ${regMatch.groupValues[4]}"
            val exact = activeVehicles.filter {
                it.regNumber.replace(Regex("[\\s-]"), "").uppercase(Locale.ROOT) == normalized
            }
            if (exact.size == 1) return Triple(exact.first(), emptyList(), display)
            if (exact.size > 1) return Triple(null, exact, display)
            // Fallback match by last 4 digits
            val last4 = regMatch.groupValues[4]
            val byLast4 = activeVehicles.filter {
                it.regNumber.replace(Regex("\\D"), "").endsWith(last4)
            }
            return when {
                byLast4.size == 1 -> Triple(byLast4.first(), emptyList(), display)
                byLast4.size > 1 -> Triple(null, byLast4, display)
                else -> Triple(null, emptyList(), display)
            }
        }
        // Check nickname or last-4 digits mention
        val lower = text.lowercase(Locale.ROOT)
        val byNick = activeVehicles.filter { v ->
            v.nickname.isNotBlank() && lower.contains(v.nickname.lowercase(Locale.ROOT))
        }
        return when {
            byNick.size == 1 -> Triple(byNick.first(), emptyList(), null)
            byNick.size > 1 -> Triple(null, byNick, null)
            else -> Triple(null, emptyList(), null)
        }
    }

    private fun findMatchingCustomers(text: String, lower: String, customers: List<Customer>): List<Customer> {
        val direct = customers.filter { c ->
            val n = c.name.trim().lowercase(Locale.ROOT)
            n.length >= 2 && (lower.contains(n) || n.split(Regex("\\s+")).any { part ->
                part.length >= 3 && lower.contains(part)
            })
        }
        if (direct.isNotEmpty()) return direct
        // Also try phone digits match
        val digits = text.filter(Char::isDigit)
        if (digits.length >= 10) {
            return customers.filter { c ->
                val p = c.phone.filter(Char::isDigit)
                p.length >= 10 && digits.contains(p.takeLast(10))
            }
        }
        return emptyList()
    }

    private fun findMatchingSuppliers(text: String, lower: String, suppliers: List<Supplier>): List<Supplier> {
        val direct = suppliers.filter { s ->
            val n = s.name.trim().lowercase(Locale.ROOT)
            n.length >= 2 && (lower.contains(n) || n.split(Regex("\\s+")).any { part ->
                part.length >= 3 && lower.contains(part)
            })
        }
        if (direct.isNotEmpty()) return direct
        val digits = text.filter(Char::isDigit)
        if (digits.length >= 10) {
            return suppliers.filter { s ->
                val p = s.phone.filter(Char::isDigit)
                p.length >= 10 && digits.contains(p.takeLast(10))
            }
        }
        return emptyList()
    }

    private fun findMatchingDrivers(text: String, lower: String, drivers: List<Driver>): List<Driver> {
        val direct = drivers.filter { d ->
            val n = d.name.trim().lowercase(Locale.ROOT)
            n.length >= 2 && (lower.contains(n) || n.split(Regex("\\s+")).any { part ->
                part.length >= 3 && lower.contains(part)
            })
        }
        if (direct.isNotEmpty()) return direct
        val digits = text.filter(Char::isDigit)
        if (digits.length >= 10) {
            return drivers.filter { d ->
                val p = d.phone.filter(Char::isDigit)
                p.length >= 10 && digits.contains(p.takeLast(10))
            }
        }
        return emptyList()
    }

    private fun extractEntityHint(text: String, lower: String): String? {
        val ignore = setOf(
            "இன்று", "நேற்று", "நாளை", "ரூபாய்", "ரூ", "கொடுத்தார்", "கொடுத்தேன்", "செலுத்தினார்",
            "செலுத்தினேன்", "கட்டினேன்", "வரவு", "பணம்", "ரொக்கம்", "காசு",
            "today", "yesterday", "tomorrow", "rupees", "rs", "inr", "paid", "received",
            "cash", "upi", "gpay", "bank", "advance", "payment", "from", "to", "for", "koduthar", "koduthen"
        )
        return text.replace(plainNumberRegex, " ")
            .replace(Regex("[₹,.-]"), " ")
            .split(Regex("\\s+"))
            .firstOrNull { token ->
                val clean = token.trim()
                clean.length >= 2 && clean.lowercase(Locale.ROOT) !in ignore && !clean.any(Char::isDigit)
            }
            ?.takeIf { !lower.isBlank() }
    }

    private fun matchesAny(lower: String, keywords: List<String>): Boolean =
        keywords.any { lower.contains(it.lowercase(Locale.ROOT)) }

    fun jobTypeFor(kind: VoiceDraftKind): JobType? = when (kind) {
        VoiceDraftKind.TRAVEL -> JobType.TRAVEL
        VoiceDraftKind.MATERIAL -> JobType.MATERIAL
        else -> null
    }
}
