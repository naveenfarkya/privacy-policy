package com.example.domain

import com.example.data.model.OwnerSubscription
import com.example.data.model.PlatformConfig
import com.example.data.model.SoftwarePlan
import com.example.data.model.SubscriptionPlanType
import kotlin.math.roundToLong

data class ResolvedOwnerPlan(
    val id: String,
    val planName: String,
    val durationDays: Long,
    val basePriceInr: Long,
    val finalPriceInr: Long,
    val discountSavedInr: Long,
    val badge: String,
    val description: String,
    val isLockedLoyaltyPlan: Boolean = false,
    val festivalOfferTitle: String = "",
    val legacyPlanType: SubscriptionPlanType = SubscriptionPlanType.CUSTOM
) {
    val monthlyEquivalentInr: Long
        get() {
            val months = (durationDays.toDouble() / 30.0).coerceAtLeast(1.0)
            return (finalPriceInr.toDouble() / months).roundToLong().coerceAtLeast(1L)
        }
}

/**
 * Resolves Library Owner software subscription plans with:
 * 1. Dynamic Admin-editable catalog plans (fallback to default Yearly ₹3,588 & Monthly ₹499 if empty).
 * 2. Price Grandfathering ("Loyalty Lock"): Once an Owner purchases a paid subscription,
 *    their originally purchased plan & price stays permanently available for THEIR renewals,
 *    even if Admin later raises prices or removes that plan for new Library Owners.
 * 3. Festival Offers: Applies Admin-configured % or flat ₹ discount cleanly on top of base prices.
 */
object SoftwarePlanPricingEngine {

    const val DEFAULT_YEARLY_ID = "default_yearly_299"
    const val DEFAULT_MONTHLY_ID = "default_monthly_499"

    fun defaultCatalogPlans(): List<SoftwarePlan> = listOf(
        SoftwarePlan(
            id = DEFAULT_YEARLY_ID,
            planName = "Yearly Plan",
            durationDays = 365L,
            priceInr = 3588L,
            badge = "Best Value • ₹299/mo",
            description = "Full 1-year StudySpace Library Panel access with student roster, WhatsApp reminders & reports.",
            active = true,
            sortOrder = 1L,
            legacyPlanType = SubscriptionPlanType.YEARLY_299.name
        ),
        SoftwarePlan(
            id = DEFAULT_MONTHLY_ID,
            planName = "Monthly Plan",
            durationDays = 30L,
            priceInr = 499L,
            badge = "Flexible Monthly",
            description = "30 days full Library Management software access. Cancel or upgrade anytime.",
            active = true,
            sortOrder = 2L,
            legacyPlanType = SubscriptionPlanType.MONTHLY_499.name
        )
    )

    fun effectiveCatalog(remotePlans: List<SoftwarePlan>): List<SoftwarePlan> {
        val source = if (remotePlans.isEmpty()) defaultCatalogPlans() else remotePlans
        return source.sortedWith(compareBy<SoftwarePlan> { it.sortOrder }.thenBy { it.priceInr })
    }

    /**
     * Returns Pair(finalPriceInr, discountSavedInr).
     * Never drops below ₹1.
     */
    fun applyFestivalDiscount(basePriceInr: Long, config: PlatformConfig): Pair<Long, Long> {
        val safeBase = basePriceInr.coerceAtLeast(1L)
        if (!config.festivalOfferEnabled) return safeBase to 0L
        val pctDiscount = if (config.festivalDiscountPercent > 0L) {
            (safeBase * config.festivalDiscountPercent.coerceIn(0L, 90L)) / 100L
        } else 0L
        val flatDiscount = config.festivalFlatDiscountInr.coerceAtLeast(0L)
        val totalDiscount = (pctDiscount + flatDiscount).coerceAtMost((safeBase - 1L).coerceAtLeast(0L))
        return (safeBase - totalDiscount) to totalDiscount
    }

    /**
     * Resolves the exact list of plans an Owner can purchase/renew:
     * - Existing paid subscribers always keep their grandfathered locked plan at their original locked price.
     * - New subscribers (or Free Trial owners who haven't purchased yet) see the current active Admin catalog prices.
     * - Active Festival Offer discounts apply automatically and show the savings.
     */
    fun resolvePlansForOwner(
        remoteCatalog: List<SoftwarePlan>,
        subscription: OwnerSubscription?,
        config: PlatformConfig
    ): List<ResolvedOwnerPlan> {
        val activeCatalog = effectiveCatalog(remoteCatalog).filter { it.active }
        val offerTitle = if (config.festivalOfferEnabled) {
            config.festivalOfferTitle.trim().ifBlank { "Festival Special Offer" }
        } else ""

        val resolved = mutableListOf<ResolvedOwnerPlan>()

        // 1. Check if Owner has a grandfathered loyalty plan lock (from any prior paid purchase)
        val lockedPlan = buildLockedLoyaltyPlanIfEligible(subscription, config, offerTitle)
        if (lockedPlan != null) {
            resolved.add(lockedPlan)
        }

        // 2. Append active Admin catalog plans (skipping duplicate of exact same locked plan ID if price is higher/equal)
        activeCatalog.forEach { plan ->
            if (lockedPlan != null &&
                plan.id == lockedPlan.id &&
                plan.priceInr >= lockedPlan.basePriceInr &&
                plan.durationDays == lockedPlan.durationDays
            ) {
                return@forEach
            }
            val (finalPrice, saved) = applyFestivalDiscount(plan.priceInr, config)
            resolved.add(
                ResolvedOwnerPlan(
                    id = plan.id,
                    planName = plan.planName.ifBlank { "Subscription Plan" },
                    durationDays = plan.durationDays.coerceAtLeast(1L),
                    basePriceInr = plan.priceInr.coerceAtLeast(1L),
                    finalPriceInr = finalPrice,
                    discountSavedInr = saved,
                    badge = plan.badge.ifBlank { "${plan.durationDays} Days Access" },
                    description = plan.description.ifBlank { "Full StudySpace Library Owner Panel access." },
                    isLockedLoyaltyPlan = false,
                    festivalOfferTitle = if (saved > 0L) offerTitle else "",
                    legacyPlanType = SubscriptionPlanType.fromRaw(plan.legacyPlanType).let {
                        if (it == SubscriptionPlanType.FREE_TRIAL) SubscriptionPlanType.CUSTOM else it
                    }
                )
            )
        }

        return resolved
    }

    private fun buildLockedLoyaltyPlanIfEligible(
        sub: OwnerSubscription?,
        config: PlatformConfig,
        offerTitle: String
    ): ResolvedOwnerPlan? {
        if (sub == null) return null

        // Explicit locked fields take priority
        if (sub.lockedPriceInr > 0L && sub.lockedDurationDays > 0L) {
            val planId = sub.lockedPlanId.ifBlank { "locked_${sub.ownerId}" }
            val planName = sub.lockedPlanName.ifBlank { sub.displayPlanName() }
            val (finalPrice, saved) = applyFestivalDiscount(sub.lockedPriceInr, config)
            return ResolvedOwnerPlan(
                id = planId,
                planName = planName,
                durationDays = sub.lockedDurationDays,
                basePriceInr = sub.lockedPriceInr,
                finalPriceInr = finalPrice,
                discountSavedInr = saved,
                badge = "Your Locked Loyalty Price",
                description = "Because you already subscribed earlier, this plan & price stays available for you permanently on renewals.",
                isLockedLoyaltyPlan = true,
                festivalOfferTitle = if (saved > 0L) offerTitle else "",
                legacyPlanType = sub.parsedPlanType.let {
                    if (it == SubscriptionPlanType.FREE_TRIAL) SubscriptionPlanType.CUSTOM else it
                }
            )
        }

        // Backward compatibility for existing paid owners created before explicit locked* fields existed
        val isPaidLegacy = sub.parsedPlanType != SubscriptionPlanType.FREE_TRIAL && sub.lastAmountPaid > 0L
        if (isPaidLegacy) {
            val duration = sub.activeDurationDays.takeIf { it > 0L } ?: sub.parsedPlanType.durationDays
            val legacyId = when (sub.parsedPlanType) {
                SubscriptionPlanType.YEARLY_299 -> DEFAULT_YEARLY_ID
                SubscriptionPlanType.MONTHLY_499 -> DEFAULT_MONTHLY_ID
                else -> "locked_${sub.ownerId}"
            }
            val (finalPrice, saved) = applyFestivalDiscount(sub.lastAmountPaid, config)
            return ResolvedOwnerPlan(
                id = legacyId,
                planName = sub.displayPlanName(),
                durationDays = duration,
                basePriceInr = sub.lastAmountPaid,
                finalPriceInr = finalPrice,
                discountSavedInr = saved,
                badge = "Your Locked Loyalty Price",
                description = "Your original subscription plan & rate stays permanently locked for you even when new user rates change.",
                isLockedLoyaltyPlan = true,
                festivalOfferTitle = if (saved > 0L) offerTitle else "",
                legacyPlanType = sub.parsedPlanType
            )
        }

        return null
    }
}
