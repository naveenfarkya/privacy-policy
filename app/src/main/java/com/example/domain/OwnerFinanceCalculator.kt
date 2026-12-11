package com.example.domain

import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.Library
import com.example.data.model.LibraryExpense
import com.example.data.model.LibraryExpenseCategory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class ExpenseCategoryTotal(
    val category: LibraryExpenseCategory,
    val totalInr: Long,
    val entryCount: Int,
    val shareFraction: Float
)

data class MonthlyProfitSummary(
    val monthKey: String,
    val monthLabel: String,
    val receivedInr: Long,
    val receivedCount: Int,
    val pendingCashDueInr: Long,
    val totalExpensesInr: Long,
    val netProfitInr: Long,
    val profitMarginPercent: Int,
    val perActiveStudentProfitInr: Long,
    val categoryTotals: List<ExpenseCategoryTotal>,
    val monthExpenses: List<LibraryExpense>
) {
    val isProfit: Boolean get() = netProfitInr >= 0L
}

data class LibraryGrowthIdea(
    val id: String,
    val tag: String,
    val title: String,
    val subtitle: String,
    val steps: List<String>,
    val shareableMessage: String? = null
)

object OwnerFinanceCalculator {

    private val monthKeyRegex = Regex("^[0-9]{4}-[0-9]{2}$")

    fun currentMonthKey(now: Date = Date()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(now)

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull()
        val month = parts.getOrNull(1)?.toIntOrNull()
        val cal = Calendar.getInstance()
        if (year != null && month != null && month in 1..12) {
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, month - 1)
            cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        cal.add(Calendar.MONTH, deltaMonths)
        return SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
    }

    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return monthKey
        if (month !in 1..12) return monthKey
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM yyyy", Locale.US).format(cal.time)
    }

    fun resolveAdmissionMonthKey(admission: Admission): String {
        val accMonth = admission.accountingMonth.trim()
        if (monthKeyRegex.matches(accMonth)) return accMonth
        val date = admission.paymentDate?.toDate()
            ?: admission.startDate?.toDate()
            ?: admission.createdAt?.toDate()
            ?: return ""
        return SimpleDateFormat("yyyy-MM", Locale.US).format(date)
    }

    fun calculateMonthlySummary(
        monthKey: String,
        admissions: List<Admission>,
        expenses: List<LibraryExpense>,
        activeStudentsCount: Long = 0L
    ): MonthlyProfitSummary {
        val receivedAdmissions = admissions.filter { adm ->
            val st = adm.parsedStatus
            adm.paymentProcessed &&
                st != AdmissionStatus.REJECTED &&
                st != AdmissionStatus.CANCELLED &&
                resolveAdmissionMonthKey(adm) == monthKey
        }

        val receivedInr = receivedAdmissions.sumOf { it.finalPayableAmount.coerceAtLeast(0L) }

        val pendingCashDueInr = admissions
            .filter { adm ->
                val st = adm.parsedStatus
                !adm.paymentProcessed &&
                    (st == AdmissionStatus.PENDING_PAYMENT || st == AdmissionStatus.PENDING_VERIFICATION) &&
                    resolveAdmissionMonthKey(adm) == monthKey
            }
            .sumOf { it.finalPayableAmount.coerceAtLeast(0L) }

        val monthExpenses = expenses
            .filter { it.expenseMonth == monthKey }
            .sortedByDescending { it.amount }

        val totalExpensesInr = monthExpenses.sumOf { it.amount.coerceAtLeast(0L) }
        val netProfitInr = receivedInr - totalExpensesInr
        val marginPercent = if (receivedInr > 0L) {
            ((netProfitInr.toDouble() / receivedInr.toDouble()) * 100.0).roundToInt()
        } else 0

        val perStudentProfit = if (activeStudentsCount > 0L) {
            netProfitInr / activeStudentsCount
        } else 0L

        val grouped = monthExpenses
            .groupBy { it.parsedCategory }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount.coerceAtLeast(0L) }
                ExpenseCategoryTotal(
                    category = cat,
                    totalInr = sum,
                    entryCount = list.size,
                    shareFraction = if (totalExpensesInr > 0L) {
                        (sum.toFloat() / totalExpensesInr.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                )
            }
            .sortedByDescending { it.totalInr }

        return MonthlyProfitSummary(
            monthKey = monthKey,
            monthLabel = formatMonthLabel(monthKey),
            receivedInr = receivedInr,
            receivedCount = receivedAdmissions.size,
            pendingCashDueInr = pendingCashDueInr,
            totalExpensesInr = totalExpensesInr,
            netProfitInr = netProfitInr,
            profitMarginPercent = marginPercent,
            perActiveStudentProfitInr = perStudentProfit,
            categoryTotals = grouped,
            monthExpenses = monthExpenses
        )
    }

    fun buildGrowthPlaybook(
        library: Library?,
        activeStudents: Long,
        monthlySummary: MonthlyProfitSummary
    ): List<LibraryGrowthIdea> {
        val libName = library?.libraryName?.trim()?.ifBlank { "Our Study Library" } ?: "Our Study Library"
        val city = library?.city?.trim()?.ifBlank { library.district.trim() } ?: "Your City"
        val monthlyFee = library?.monthlyFee?.takeIf { it > 0L } ?: 600L
        val totalSeats = library?.totalSeats?.coerceAtLeast(0L) ?: 0L
        val emptySeats = (totalSeats - activeStudents).coerceAtLeast(0L)
        val facilitiesLine = library?.facilities?.take(5)?.joinToString(" • ")
            ?.ifBlank { "Quiet Study Zone • High-Speed Wi-Fi • RO Water • AC & Power Backup" }
            ?: "Quiet Study Zone • High-Speed Wi-Fi • RO Water • AC & Power Backup"
        val referralUrl = library?.id?.takeIf { it.isNotBlank() }?.let {
            LibraryReferralManager.buildPlayStoreReferralUrl(it)
        }.orEmpty()
        val linkLine = if (referralUrl.isNotBlank()) "\nDirect Seat Book / App Link:\n$referralUrl" else ""

        val whatsappPromo = buildString {
            append("$libName, $city — Admissions Open!\n")
            append("Peaceful self-study library for serious exam preparation (UPSC, State PSC, SSC, Banking, Police, NEET/JEE).\n\n")
            append("Facilities: $facilitiesLine\n")
            append("Monthly Fee starts at ${AccountingEngine.formatInr(monthlyFee)}/month\n")
            if (emptySeats > 0L) {
                append("Limited Seats Left: Only $emptySeats seats available — Book your 1-Day FREE Demo today!\n")
            } else {
                append("Book your seat or join our priority waitlist today!\n")
            }
            if (!library?.contactNumber.isNullOrBlank()) {
                append("Call / WhatsApp: ${library?.contactNumber}\n")
            }
            append(linkLine)
        }.trim()

        val referFriendMsg = buildString {
            append("$libName — Refer a Friend Offer!\n")
            append("Invite your friend to join $libName and earn a special referral reward on your next month's fee!\n")
            append("Quiet study zone + High-Speed Wi-Fi + RO Water + comfortable seats.$linkLine")
        }.trim()

        val freeTrialMsg = buildString {
            append("1-Day FREE Trial Seat at $libName ($city)!\n")
            append("Experience our calm study atmosphere, fast Wi-Fi, and comfortable seating completely FREE for 1 day before joining.\n")
            if (!library?.contactNumber.isNullOrBlank()) {
                append("Call / WhatsApp to book your free demo seat: ${library?.contactNumber}")
            }
            append(linkLine)
        }.trim()

        return listOf(
            LibraryGrowthIdea(
                id = "whatsapp_status_groups",
                tag = "Zero Cost • Fast Result",
                title = "WhatsApp Status & Local Student Groups Promo",
                subtitle = "Post weekly in college, coaching & exam-prep WhatsApp groups with your direct StudySpace booking link.",
                steps = listOf(
                    "Send the ready promo message below to 5 nearby coaching/college groups every Monday morning.",
                    "Put 2 neat photos of your clean desks & lighting on WhatsApp Status twice a week.",
                    "Students who tap your StudySpace link are automatically mapped to $libName!"
                ),
                shareableMessage = whatsappPromo
            ),
            LibraryGrowthIdea(
                id = "refer_a_friend",
                tag = "Highest Conversion",
                title = "Bring-a-Friend ₹100 Discount Offer",
                subtitle = "Your current $activeStudents students are your strongest promoters — reward them for bringing classmates.",
                steps = listOf(
                    "Offer ₹100 off next month's fee to any student who brings 1 new paid friend.",
                    "Put a small printed notice at your entry desk & share the message below with existing students.",
                    "Even 5 referrals add ${AccountingEngine.formatInr(5L * monthlyFee)}/month extra revenue!"
                ),
                shareableMessage = referFriendMsg
            ),
            LibraryGrowthIdea(
                id = "free_one_day_demo",
                tag = "Trust Builder",
                title = "Free 1-Day Demo Seat Pass",
                subtitle = "Students hesitate to pay upfront without trying the seat & quietness — remove that friction.",
                steps = listOf(
                    "Invite nearby coaching students to sit for 4–6 hours FREE for 1 day.",
                    "During the trial, ensure clean desk, cool water, fast Wi-Fi, and take their mobile number.",
                    "Follow up the same evening with a 1-month or 3-month discounted joining plan."
                ),
                shareableMessage = freeTrialMsg
            ),
            LibraryGrowthIdea(
                id = "shift_slots_revenue",
                tag = "Double Seat Income",
                title = "Morning, Afternoon & Night Shift Plans",
                subtitle = "Increase revenue per seat without paying extra building rent or electricity.",
                steps = listOf(
                    "Create affordable 6-hour Morning (6 AM–12 PM) & Afternoon (12 PM–6 PM) plans in My Library → Plans.",
                    "Two shift students on 1 physical desk can earn 30%–50% more than a single full-day seat.",
                    "Add a 3-Month / 6-Month bundle discount (e.g., 10% off) to lock in cash flow early."
                )
            ),
            LibraryGrowthIdea(
                id = "coaching_tieups_posters",
                tag = "Local Reach",
                title = "Nearby Coaching & Hostel QR Posters",
                subtitle = "Reach exam aspirants right where they already study and stay.",
                steps = listOf(
                    "Print your StudySpace Library QR Poster (from My Library tab) and place it near local Xerox shops, tea stalls, boys/girls hostels, and coaching notice boards.",
                    "Partner with 2–3 local coaching teachers — offer their students a ₹50–₹100 welcome discount.",
                    "Highlight upcoming exam batches (MP Police, SSC, UPSC, Banking, NEET/JEE)."
                )
            ),
            LibraryGrowthIdea(
                id = "google_maps_reviews",
                tag = "Long-Term Growth",
                title = "Exact GPS Pin + 5-Star Student Reviews",
                subtitle = "Show up first when students search 'best library near me' on Google Maps & StudySpace.",
                steps = listOf(
                    "Ensure your Exact On-Site GPS location is pinned inside My Library so students get 1-tap Directions.",
                    "Ask your happy students to leave a 5-star review on StudySpace and Google Maps with real photos.",
                    if (monthlySummary.totalExpensesInr > 0L) {
                        "Track Rent, Cleaning, Water, Wi-Fi & Electricity monthly to protect your profit margin (${monthlySummary.profitMarginPercent}%)."
                    } else {
                        "Log your monthly Rent, Cleaning, Water, Wi-Fi & Electricity bills to see your real Net Profit every month."
                    }
                )
            )
        )
    }

    fun buildAiGrowthContext(
        library: Library?,
        activeStudents: Long,
        monthlySummary: MonthlyProfitSummary
    ): String {
        val libName = library?.libraryName?.ifBlank { "My Study Library" } ?: "My Study Library"
        val location = listOfNotNull(
            library?.city?.takeIf { it.isNotBlank() },
            library?.district?.takeIf { it.isNotBlank() && !it.equals(library.city, ignoreCase = true) },
            library?.state?.takeIf { it.isNotBlank() }
        ).joinToString(", ").ifBlank { "India" }
        val totalSeats = library?.totalSeats ?: 0L
        val emptySeats = (totalSeats - activeStudents).coerceAtLeast(0L)
        val monthlyFee = library?.monthlyFee ?: 0L
        val facilities = library?.facilities?.joinToString(", ")?.ifBlank { "Standard self-study library" }
            ?: "Standard self-study library"

        return buildString {
            appendLine("Library Name: $libName")
            appendLine("Location: $location")
            appendLine("Total Seats: $totalSeats | Active Students: $activeStudents | Empty Seats: $emptySeats")
            appendLine("Monthly Seat Fee: ${AccountingEngine.formatInr(monthlyFee)}")
            appendLine("Facilities: $facilities")
            appendLine("Month (${monthlySummary.monthLabel}) Fees Received: ${AccountingEngine.formatInr(monthlySummary.receivedInr)}")
            appendLine("Month Total Expenses: ${AccountingEngine.formatInr(monthlySummary.totalExpensesInr)}")
            appendLine("Month Net Profit: ${AccountingEngine.formatInr(monthlySummary.netProfitInr)}")
        }.trim()
    }
}
