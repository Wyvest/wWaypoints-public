package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.dev.DeveloperPreviewState
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.theme.PolyTheme

// Body of the native membership window: the classic MembershipOfferRenderer regions (title,
// rule, price card with benefits / perks / benefit grid, status, primary action, free party
// preview, Patreon tiers link or billing note, Back and Connect). Owned by the share port.

private val BENEFIT_ICONS = mapOf(
    "sharing_sent" to "upload", "folder_open" to "folder", "folder_closed" to "cloud", "nav_integrations" to "star",
)
private val PARTY_PERK_ICONS = listOf("group", "upload", "star")

@Composable
internal fun ColumnScope.MembershipBody(c: MembershipController, close: () -> Unit) {
    c.version
    val theme = PolyTheme.current
    val offer = c.offer
    MembershipHeader(c.detailed)
    Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(offer.title, style = PolyTheme.typography.display, legacyFormatting = false)
        Text(offer.rule, legacyFormatting = false)
        when {
            offer == MembershipOffer.PARTY -> PartyBenefits()
            offer.oneTime() -> SendBenefits()
            offer.showsBenefitGrid() -> PriceCard(GeneralMembershipBenefits.PRICE_NOTE)
            else -> PerkText(MembershipOfferLayout.EXTRA, theme.mutedText)
        }
        if (offer.showsBenefitGrid()) BenefitGrid()
        val status = c.statusText()
        if (status.isNotBlank()) {
            Text(status, color = if (c.ready) PolyTheme.accent else theme.mutedText, maxLines = MembershipOfferLayout.STATUS_LINES,
                legacyFormatting = false)
        }
        if (offer.showsBenefitGrid()) TierNote(GeneralMembershipBenefits.TIER_NOTE)
        TextButton(
            c.primaryLabel, c::runPrimary, Modifier.fillMaxWidth().height(MembershipOfferLayout.ACTION_HEIGHT.dp),
            style = ControlStyle.Primary, enabled = c.primaryEnabled, fillWidth = true,
            leading = if (offer == MembershipOffer.PARTY && c.primary == MembershipOffer.Action.MEMBERSHIP) {
                { Icon("lightning-01", null, Modifier.size(16.dp)) }
            } else null,
        )
        if (c.renderedFreeOffer) FreePreviewCard(c)
        if (c.detailed) {
            TextButton(SendMembershipBenefits.TIERS_LINK, c::openMembership, Modifier.fillMaxWidth(), style = ControlStyle.Ghost)
        } else {
            Text(
                if (c.ready) "Nothing is sent automatically."
                else if (offer == MembershipOffer.PARTY) PartyMembershipBenefits.BILLING else MembershipOfferLayout.BILLING,
                color = theme.mutedText, legacyFormatting = false,
            )
        }
    }
    if (c.detailed) Divider()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(offer.returnLabel, close, Modifier.width(MembershipOfferLayout.BACK_WIDTH.dp))
        Box(Modifier.weight(1f))
        TextButton(c.connectLabel, c::connectOrRefresh, style = ControlStyle.Ghost, enabled = c.connectEnabled)
    }
}

@Composable
private fun MembershipHeader(detailed: Boolean) {
    val theme = PolyTheme.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (detailed) {
            Text("wWaypoints", Modifier.weight(1f), style = PolyTheme.typography.bodyMedium)
            Text("Patreon", color = theme.mutedText)
        } else {
            Text("wWaypoints / Patreon", Modifier.fillMaxWidth(), style = PolyTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
    Divider()
}

/** "$3" with its note, in a card (classic price card). */
@Composable
private fun PriceCard(note: String, extra: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(PartyMembershipBenefits.PRICE, color = PolyTheme.accent, style = PolyTheme.typography.display)
        Text(note, Modifier.weight(1f), legacyFormatting = false)
        extra?.invoke()
    }
}

@Composable
private fun SendBenefits() {
    PriceCard(SendMembershipBenefits.PRICE_NOTE)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SendMembershipBenefits.BENEFITS.forEach { benefit ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(BENEFIT_ICONS[benefit.icon()] ?: "star", null, Modifier.size(16.dp), tint = PolyTheme.accent)
                Column {
                    PerkText(benefit.title(), PolyTheme.current.textColor)
                    Text(benefit.description(), color = PolyTheme.current.mutedText, legacyFormatting = false)
                }
            }
        }
    }
    TierNote(SendMembershipBenefits.TIER_NOTE)
}

@Composable
private fun PartyBenefits() {
    val theme = PolyTheme.current
    Row(
        Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(PartyMembershipBenefits.PRICE, color = PolyTheme.accent, style = PolyTheme.typography.display)
                Text("/ month")
            }
            Text(PartyMembershipBenefits.PRICE_NOTE, color = theme.mutedText)
        }
        Icon("lightning-01", null, Modifier.size(28.dp), tint = PolyTheme.accent)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PartyMembershipBenefits.PERKS.forEachIndexed { index, perk ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(PARTY_PERK_ICONS[index], null, Modifier.size(16.dp), tint = PolyTheme.accent)
                PerkText(perk, theme.textColor)
            }
        }
    }
    TierNote(PartyMembershipBenefits.TIER_NOTE)
}

/** Classic GeneralMembershipBenefits two-column grid of benefit cards. */
@Composable
private fun BenefitGrid() {
    val theme = PolyTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(GeneralMembershipBenefits.CARD_GAP.dp)) {
        GeneralMembershipBenefits.BENEFITS.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(GeneralMembershipBenefits.CARD_GAP.dp)) {
                row.forEach { benefit ->
                    Column(
                        Modifier.weight(1f).cardSurface(hoverGlow = false, border = CardBorder.Solid)
                            .padding(GeneralMembershipBenefits.CARD_PADDING.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(BENEFIT_ICONS[benefit.icon()] ?: "star", null, Modifier.size(16.dp), tint = PolyTheme.accent)
                        PerkText(benefit.title(), theme.textColor)
                        Text(benefit.description(), color = theme.mutedText, legacyFormatting = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun TierNote(text: String) {
    Text(text, color = PolyTheme.current.mutedText, style = PolyTheme.typography.body.copy(fontStyle = FontStyle.Italic),
        legacyFormatting = false)
}

/** A perk title; the early-access asterisk explains the tier on hover (classic EarlyAccessPerk). */
@Composable
private fun PerkText(text: String, color: androidx.compose.ui.graphics.Color) {
    if (!text.endsWith("*")) {
        Text(text, color = color, legacyFormatting = false)
        return
    }
    TooltipBox(EarlyAccessPerk.TOOLTIP) { Text(text, color = color, legacyFormatting = false) }
}

/** Classic DeveloperFreePreviewButton: power the party for free until the offer expires. */
@Composable
private fun FreePreviewCard(c: MembershipController) {
    val theme = PolyTheme.current
    Row(
        Modifier.fillMaxWidth().selectableCard(false, c::powerForFree, DeveloperPreviewState.FREE_TITLE, enabled = !c.powering)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon("folder", null, Modifier.size(16.dp), tint = theme.mutedText)
        Column {
            Text(DeveloperPreviewState.FREE_TITLE, legacyFormatting = false)
            Text(DeveloperPreviewState.expiryLabel(c.renderedFreeUntil), color = theme.mutedText, legacyFormatting = false)
        }
    }
}
