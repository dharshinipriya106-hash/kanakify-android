package com.example.domain

enum class BusinessType(val labelEn: String, val labelTa: String) {
    TRAVELS("Travels", "டிராவல்ஸ்"),
    MATERIALS("Building Materials", "கட்டுமானப் பொருட்கள்"),
    BOTH("Travels & Materials", "டிராவல்ஸ் & பொருட்கள்")
}

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    TAMIL("ta", "தமிழ்")
}

enum class VehicleCategory(val labelEn: String, val labelTa: String) {
    TOURIST_VAN("Tourist Van", "டூரிஸ்ட் வேன்"),
    BUS("Bus", "பேருந்து"),
    CAR("Car", "கார்"),
    TIPPER_LORRY("Tipper Lorry", "டிப்பர் லாரி"),
    TRACTOR("Tractor", "டிராக்டர்"),
    OTHER("Other", "மற்றவை")
}

enum class CustomerType(val labelEn: String, val labelTa: String) {
    INDIVIDUAL("Individual", "தனிநபர்"),
    CONTRACTOR("Contractor", "ஒப்பந்ததாரர்"),
    ENGINEER("Engineer", "பொறியாளர்"),
    OTHER("Other", "மற்றவை")
}

enum class JobStatus(val labelEn: String, val labelTa: String) {
    PLANNED("Planned", "திட்டமிட்டது"),
    ONGOING("Ongoing", "நடைபெறுகிறது"),
    COMPLETED("Completed", "முடிந்தது"),
    CANCELLED("Cancelled", "ரத்து")
}

enum class PaymentMode(val labelEn: String, val labelTa: String) {
    CASH("Cash", "ரொக்கம்"),
    UPI("UPI", "UPI"),
    BANK("Bank Transfer", "வங்கிப் பரிமாற்றம்"),
    OTHER("Other", "மற்றவை")
}

enum class PartyType {
    CUSTOMER,
    SUPPLIER
}

enum class JobType {
    TRAVEL,
    MATERIAL
}

enum class ExpenseCategory(val labelEn: String, val labelTa: String) {
    FUEL("Fuel / Diesel", "எரிபொருள் / டீசல்"),
    DRIVER_BATA("Driver Wages / Bata", "ஓட்டுநர் கூலி / படா"),
    MAINTENANCE("Maintenance / Repair", "பராமரிப்பு / பழுது"),
    TOLL("Toll", "சுங்கம்"),
    TYRE("Tyre", "டயர்"),
    INSURANCE("Insurance", "காப்பீடு"),
    FITNESS("Fitness Certificate", "FC சான்றிதழ்"),
    TAX("Road Tax", "வரி"),
    OTHER("Other", "மற்றவை")
}

enum class DocType(val labelEn: String, val labelTa: String) {
    FC("FC / Fitness", "FC / தகுதி"),
    INSURANCE("Insurance", "காப்பீடு"),
    PERMIT("Permit", "அனுமதி"),
    PUC("PUC / Pollution", "PUC / புகை"),
    TAX("Road Tax", "சாலை வரி"),
    CUSTOM("Custom", "பிற ஆவணம்")
}

object DefaultCatalog {
    val commonMaterials = listOf(
        "River Sand",
        "M-Sand",
        "P-Sand",
        "Blue Metal (20mm)",
        "Blue Metal (12mm)",
        "Cement",
        "Aggregate",
        "Gravel / Soil",
        "Bricks"
    )

    val commonUnits = listOf("Unit", "Ton", "Bag", "Load", "CFT", "Brass")

    val reminderOptionsDays = listOf(30, 15, 7)

    const val DEFAULT_APP_NAME = "Kanakify"
    const val BRAND_TAGLINE = "Your Money. Your Control."
    const val HERO_TAGLINE = "Every Rupee Counts."
}
