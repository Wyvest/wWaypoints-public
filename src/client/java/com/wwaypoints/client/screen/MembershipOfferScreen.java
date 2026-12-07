package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.SharingAuthService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.net.URI;

/** Reversible contextual offer; billing and secure account linking remain separate actions. */
public final class MembershipOfferScreen extends ScaledModalScreen {
	private static final URI MEMBERSHIP_URI = URI.create("https://www.patreon.com/wSmoothie/membership");
	private MembershipOffer offer;
	private final Boolean creditPreview;
	private final String selectionDetail;
	private final SharingAuthService auth = SharingAuthService.get();
	private final EarlyAccessPerk earlyAccessPerk = new EarlyAccessPerk();
	private final MembershipCelebrationTrigger celebration = new MembershipCelebrationTrigger(auth.snapshot().paid());
	private SharingAuthService.Snapshot renderedAccount;
	private String notice = "";
	private boolean checking;
	private boolean connectAfterVerification;
	private boolean syncRequested;
	private boolean renderedPartyPowered;
	private boolean offerRequested;
	private MembershipOfferLayout layout;
	private java.time.LocalDate renderedFreeUntil;
	private boolean renderedFreeOffer, renderedTrial;
	private String renderedOfferStatus = "";
	private boolean powering;
	private boolean activatingParty;
	/**
	 * When another activation attempt is allowed, or zero when none is pending.
	 *
	 * A failed attempt used to re-arm immediately and rebuild, which called
	 * activation again in the same breath. The usual failure is sharing
	 * backpressure, which refuses instantly until its cooldown expires, so that
	 * was a tight loop that never got anywhere and never said so.
	 */
	private long activationRetryAt;
	/** Automatic attempts already made, so retrying stays bounded. */
	private int activationAttempts;
	/** The party those attempts were spent on, so a new one starts fresh. */
	private String activationParty = "";
	private final com.wwaypoints.client.sharing.SharingOfferService offers = com.wwaypoints.client.sharing.SharingOfferService.get();

	private boolean freeOfferVisible() {
		return offer == MembershipOffer.PARTY && !displayAccount().paid() && !partyPowered()
			&& (offers.snapshot().partyAvailable() || com.wwaypoints.client.dev.DeveloperPreviewState.freeUntil() != null);
	}

	private java.time.LocalDate freePreviewDate() {
		return !freeOfferVisible() ? null : offers.snapshot().partyAvailable() ? offers.snapshot().expiresOn()
			: com.wwaypoints.client.dev.DeveloperPreviewState.freeUntil();
	}

	private MembershipOfferScreen(Screen parent, MembershipOffer offer, String summary, String detail) {
		this(parent, offer, summary, detail, null);
	}

	private MembershipOfferScreen(Screen parent, MembershipOffer offer, String summary, String detail, Boolean creditPreview) {
		super(parent, Component.literal("wWaypoints / Patreon"), MembershipOfferLayout.WIDTH, 1000, 0);
		this.offer = offer;
		this.creditPreview = creditPreview;
		this.offer = currentOffer();
		this.selectionDetail = detail.isBlank() ? summary : detail;
	}

	/** Read by the OneClient-native membership window. */
	MembershipOffer offer() { return offer; }
	Boolean creditPreview() { return creditPreview; }
	String selectionDetail() { return selectionDetail; }

	static void openCreditPreview(Screen parent, boolean exhausted) {
		if (!com.wwaypoints.client.dev.DeveloperPreviewState.enabled()) return;
		ScreenPopupHost.open(parent, new MembershipOfferScreen(parent, MembershipOffer.ONE_TIME, "", "", exhausted));
	}

	private MembershipOffer currentOffer() {
		if (!offer.oneTime()) return offer;
		boolean exhausted = creditPreview != null ? creditPreview : !displayAccount().paid()
			&& com.wwaypoints.client.sharing.SharingCreditPolicy.exhausted();
		return exhausted ? MembershipOffer.ONE_TIME_EXHAUSTED : MembershipOffer.ONE_TIME;
	}

	static void open(Screen parent, MembershipOffer offer, String summary, String detail) {
		ScreenPopupHost.open(parent, new MembershipOfferScreen(parent, offer, summary, detail));
	}

	static void openParty(Screen parent) {
		open(parent, MembershipOffer.PARTY, "Your Hoplite Party Folder", "");
	}

	@Override protected int minimumLayoutWidth() { return MembershipOfferLayout.WIDTH + 24; }
	@Override protected int minimumLayoutHeight() { return SharingUnavailableUi.minimumHeight(measure().height() + 24); }

	@Override protected int modalPanelBackground() {
		return (offer.oneTime() || offer.showsBenefitGrid()) ? 0xFF11141C : super.modalPanelBackground();
	}

	@Override protected void renderModalHeaderTitle(GuiGraphics graphics) {
		if (!offer.oneTime() && !offer.showsBenefitGrid()) {
			super.renderModalHeaderTitle(graphics);
			return;
		}
		graphics.drawString(font, "wWaypoints", panelX + MembershipOfferLayout.PADDING, panelY + 8, UiTheme.text(), false);
		graphics.drawString(font, "Patreon", panelX + panelWidth - MembershipOfferLayout.PADDING - font.width("Patreon"),
			panelY + 8, UiTheme.textMuted(), false);
		graphics.hLine(panelX, panelX + panelWidth - 1, panelY + 24, UiTheme.controlBorder());
	}

	private MembershipOfferLayout measure() {
		String status = statusText();
		int statusLines = status.isBlank() ? 0 : font.split(Component.literal(status),
			MembershipOfferLayout.WIDTH - MembershipOfferLayout.PADDING * 2).size();
		return MembershipOfferLayout.measure(offer, font.lineHeight,
			(text, width) -> font.split(text.equals(PartyMembershipBenefits.TIER_NOTE)
				? Component.literal(text).withStyle(net.minecraft.ChatFormatting.ITALIC) : Component.literal(text), width).size(), statusLines,
			!freeOfferVisible() ? 0 : DeveloperFreePreviewButton.height(font,
				MembershipOfferLayout.WIDTH - MembershipOfferLayout.PADDING * 2, freePreviewDate()));
	}

	@Override
	protected void initModal() {
		if (SharingUnavailableUi.buildIfBlocked(this, null, "Membership cannot restore sharing access for a blocked version.")) return;
		if (!previewing() && !offerRequested) {
			offerRequested = true;
			offers.reload();
		}
		offer = currentOffer();
		layout = measure();
		renderedFreeUntil = freePreviewDate();
		renderedFreeOffer = freeOfferVisible();
		renderedTrial = MembershipOffer.trialAvailable();
		renderedOfferStatus = offers.statusMessage();
		panelHeight = layout.height();
		panelY = (height - panelHeight) / 2;
		renderedAccount = displayAccount();
		renderedPartyPowered = partyPowered();
		if (!renderedAccount.paid()) syncRequested = false;
		int x = panelX + MembershipOfferLayout.PADDING;
		int w = panelWidth - MembershipOfferLayout.PADDING * 2;
		boolean signedIn = renderedAccount.status() == SharingAuthService.Status.SIGNED_IN;
		MembershipOffer.Action primary = creditPreview != null ? MembershipOffer.Action.MEMBERSHIP
			: MembershipOffer.action(renderedAccount.paid(), renderedPartyPowered, signedIn);
		MembershipOfferButton membership = new MembershipOfferButton(x, panelY + layout.action(), w, MembershipOfferLayout.ACTION_HEIGHT,
			switch (primary) { case CONTINUE -> "Continue"; case VERIFY -> "Verify access"; case MEMBERSHIP -> offer.action(renderedTrial); },
			offer.accent(), false,
			switch (primary) { case CONTINUE -> this::continueToParent; case VERIFY -> this::connectOrRefresh; case MEMBERSHIP -> this::openMembership; })
			.withPowerEffect(offer == MembershipOffer.PARTY && primary == MembershipOffer.Action.MEMBERSHIP)
			.withAccentTreatment((offer.oneTime() || offer.showsBenefitGrid()) && primary == MembershipOffer.Action.MEMBERSHIP);
		membership.active = primary != MembershipOffer.Action.VERIFY
			|| (!checking && renderedAccount.status() != SharingAuthService.Status.CHECKING
				&& renderedAccount.status() != SharingAuthService.Status.STARTING);
		addModalWidget(membership);
		if (offer.oneTime() || offer.showsBenefitGrid()) addModalWidget(new MembershipOfferButton(x, panelY + layout.billing(),
			w, 20, SendMembershipBenefits.TIERS_LINK, UiTheme.textMuted(), true, this::openMembership).withLinkAlignment(false));
		if (renderedFreeOffer) {
			var free = new DeveloperFreePreviewButton(x, panelY + layout.freePreview(), w, layout.freePreviewHeight(),
				renderedFreeUntil, this::powerForFree);
			free.active = !powering;
			addModalWidget(free);
		}
		String linkLabel = switch (renderedAccount.status()) {
			case CHECKING, STARTING -> "Verifying…";
			case WAITING -> "Restart connection";
			case ERROR, SIGNED_OUT -> "Already a member? Connect";
			default -> checking ? "Checking…" : renderedAccount.patreonConnected()
				? MembershipOffer.connectionLabel(renderedAccount.paid(), true)
				: "Already a member? Connect";
		};
		int connectX = x + MembershipOfferLayout.BACK_WIDTH + MembershipOfferLayout.GAP;
		MembershipOfferButton connect = new MembershipOfferButton(connectX, panelY + layout.footer(),
			w - MembershipOfferLayout.BACK_WIDTH - MembershipOfferLayout.GAP, MembershipOfferLayout.FOOTER_HEIGHT,
			renderedPartyPowered ? "Party powered" : linkLabel, offer.accent(), true, this::connectOrRefresh);
		if (offer.oneTime() || offer.showsBenefitGrid()) connect.withLinkAlignment(true);
		connect.active = !checking && !renderedPartyPowered && renderedAccount.status() != SharingAuthService.Status.CHECKING
			&& renderedAccount.status() != SharingAuthService.Status.STARTING;
		addModalWidget(connect);
		addModalWidget(new MembershipOfferButton(x, panelY + layout.footer(), MembershipOfferLayout.BACK_WIDTH,
			MembershipOfferLayout.FOOTER_HEIGHT, offer.returnLabel, UiTheme.textMuted(), false, this::closeToParent));
		if (!previewing() && signedIn && renderedAccount.paid() && !syncRequested) {
			syncRequested = true;
			WaypointSharingService.get().requestSync();
			PartySyncService.get().requestImmediateSync();
			activateLocalPartyIfNeeded();
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		if (previewing()) {
			if (!displayAccount().equals(renderedAccount)) rebuild();
			return;
		}
		offers.refresh();
		SharingAuthService.Snapshot account = auth.snapshot();
		if (offer != currentOffer() || !account.equals(renderedAccount) || renderedPartyPowered != partyPowered()
			|| !java.util.Objects.equals(renderedFreeUntil, freePreviewDate()) || renderedFreeOffer != freeOfferVisible()
			|| renderedTrial != MembershipOffer.trialAvailable() || !renderedOfferStatus.equals(offers.statusMessage())) rebuild();
		if (connectAfterVerification && account.status() == SharingAuthService.Status.SIGNED_IN) {
			connectAfterVerification = false;
			startPatreonLink();
		}
		long now = System.currentTimeMillis();
		if (activationRetryAt != 0L && now >= activationRetryAt) {
			activationRetryAt = 0L;
			syncRequested = false;
			rebuild();
		}
	}

	private void openMembership() {
		if (previewing()) return;
		try {
			Util.getPlatform().openUri(MEMBERSHIP_URI);
			notice = MembershipOffer.trialAvailable() ? "Check trial availability and terms on Patreon, then connect your account here."
				: "Choose a sharing tier, then connect your Patreon account here.";
		} catch (Throwable ignored) {
			notice = "Could not open your browser. Visit patreon.com/wSmoothie/membership, then return here.";
		}
		rebuild();
	}

	private void connectOrRefresh() {
		if (previewing()) return;
		SharingAuthService.Snapshot account = auth.snapshot();
		if (account.status() == SharingAuthService.Status.WAITING) {
			auth.restartBrowserConnection(this::accountChanged);
			return;
		}
		if (account.status() != SharingAuthService.Status.SIGNED_IN) {
			connectAfterVerification = !account.patreonConnected();
			auth.retryMinecraftAuthentication(this::accountChanged);
		} else if (account.patreonConnected()) checkMembership();
		else startPatreonLink();
	}

	private void startPatreonLink() {
		celebration.linking();
		auth.startSignIn("", this::accountChanged);
	}

	private void continueToParent() {
		if (previewing()) { closeToParent(); return; }
		var account = auth.snapshot();
		boolean celebrate = celebration.continueWith(account.status() == SharingAuthService.Status.SIGNED_IN, account.paid());
		// Resolve the existing popup stack first so playback returns to the same hosted feature screen.
		closeToParent();
		if (celebrate) MembershipCelebrationOverlay.start(
			com.wwaypoints.client.compat.ClientScreenCompat.screen(net.minecraft.client.Minecraft.getInstance()));
	}

	private void checkMembership() {
		if (checking) return;
		checking = true;
		offers.reload();
		notice = "Checking your current membership…";
		boolean started = auth.refreshMembership(() -> {
			checking = false;
			SharingAuthService.Snapshot account = auth.snapshot();
			notice = account.status() != SharingAuthService.Status.SIGNED_IN ? account.message()
				: account.paid() ? "Membership active. Continue when you're ready."
				: account.patreonConnected() ? com.wwaypoints.client.sharing.SharingMembershipStatus.description(account)
				: "Connect the Patreon account with your membership to this Minecraft account.";
			accountChanged();
		});
		if (!started) {
			checking = false;
			notice = "An account check is already running. Try again in a moment.";
		}
		rebuild();
	}

	private void accountChanged() {
		if (ScreenPopupHost.isActive(this)) rebuild();
	}

	/** Shortest gap between activation attempts, when the server names none. */
	private static final long ACTIVATION_RETRY_MS = 5_000L;

	/**
	 * Automatic attempts before the screen gives up and leaves the reason on
	 * screen.
	 *
	 * Retrying is bounded on purpose. The screen can stay open indefinitely, so
	 * an unbounded retry is a timer against the backend for as long as somebody
	 * leaves this menu up, which is exactly the load the activation is failing
	 * on in the first place. A handful of attempts covers a passing burst of
	 * backpressure; anything longer than that is a real problem the player
	 * should be told about rather than one the client should keep hammering.
	 */
	private static final int ACTIVATION_ATTEMPTS = 3;

	/**
	 * A synchronization can refresh a party the backend already knows about, but it cannot register
	 * one it has never seen. A local-only party therefore stays local-only no matter how many times
	 * it is synchronized, and the status line sits on "Activating party sync" forever waiting for a
	 * transition that nothing was going to perform. Create it once instead, the same way the free
	 * path does, and report a failure rather than waiting in silence.
	 */
	private void activateLocalPartyIfNeeded() {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		PartySyncService service = PartySyncService.get();
		var party = service.snapshot();
		if (activatingParty || !party.present() || !party.localOnly() || !service.onCurrentNetwork()) return;
		// A different party gets its own attempts. Otherwise one party that
		// exhausted them would stop the next one from ever being registered.
		String identity = party.partyId() + "@" + party.owner();
		if (!identity.equals(activationParty)) {
			activationParty = identity;
			activationAttempts = 0;
			notice = "";
		}
		activatingParty = true;
		activationAttempts++;
		offers.activateParty(result -> {
			activatingParty = false;
			if (!result.successful()) {
				notice = result.error();
				if (activationAttempts < ACTIVATION_ATTEMPTS) {
					// Come back when the backend said to. It refuses instantly
					// while its cooldown runs, so retrying sooner only spends
					// requests to be told the same thing again.
					activationRetryAt = System.currentTimeMillis()
						+ Math.max(ACTIVATION_RETRY_MS, offers.sharingCooldownMillis());
				}
			}
			if (ScreenPopupHost.isActive(this)) rebuild();
		});
	}

	private void powerForFree() {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		if (previewing()) return;
		if (powering) return;
		if (!offers.snapshot().partyAvailable()) {
			notice = "Developer preview only. No free access or party syncing was enabled.";
			rebuild(); return;
		}
		powering = true;
		offers.powerParty(result -> {
			powering = false;
			notice = result.successful() ? "Party powered for free. Each new party needs its own activation." : result.error();
			if (ScreenPopupHost.isActive(this)) rebuild();
		});
		rebuild();
	}

	private void rebuild() {
		clearWidgets();
		initModal();
	}

	/**
	 * Whether the party in front of the player is already funded.
	 *
	 * Reads powered() rather than the status. The status also reflects whether the
	 * requester's own presence has registered on the party's network, so a guest
	 * whose heartbeat had not landed yet saw "waiting_for_host" and was asked to
	 * power a party their friend had already powered, while the friend's client
	 * showed it powered. Funding is a property of the party; being able to use it
	 * right now is a property of the reader.
	 */
	private boolean partyPowered() {
		if (com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive()) return false;
		if (offer != MembershipOffer.PARTY) return false;
		PartySyncService service = PartySyncService.get();
		var party = service.snapshot();
		return party.present() && service.onCurrentNetwork() && !party.localOnly() && party.powered();
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (SharingUnavailableUi.renderIfBlocked(this, graphics)) return;
		earlyAccessPerk.beginFrame(mouseX, mouseY);
		MembershipOfferRenderer.render(graphics, font, offer, layout, panelX, panelY,
			statusText(), creditPreview == null && renderedAccount.status() == SharingAuthService.Status.SIGNED_IN
				&& (renderedAccount.paid() || renderedPartyPowered), earlyAccessPerk);
	}

	@Override
	protected void renderScreenOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		earlyAccessPerk.renderTooltip(graphics, mouseX, mouseY);
	}

	private String statusText() {
		if (creditPreview != null) return "Preview only — no credits spent or membership changed.";
		var account = displayAccount();
		if (com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive()) {
			return "Preview only. " + (account.patreonConnected()
				? com.wwaypoints.client.sharing.SharingMembershipStatus.description(account) : "Free account; no Patreon membership connected.");
		}
		if (account.message().startsWith("Browser check ended.")) return account.message();
		String status = notice.isBlank() ? offer == MembershipOffer.PARTY
			? offers.statusMessage() : selectionDetail : notice;
		if (account.status() != SharingAuthService.Status.SIGNED_IN) status = account.message();
		else if (partyPowered()) status = "Your party is powered. Everyone can join free.";
		else if (account.paid()) {
			boolean activating = offer == MembershipOffer.PARTY
				&& PartyMembershipPrompt.visible();
			// A failure reason outranks the progress line. This branch used to
			// overwrite notice unconditionally, so a paid member whose
			// activation was being refused saw "Activating party sync" forever
			// and never learned anything had gone wrong or would be retried.
			if (activating && !notice.isBlank()) status = notice;
			else status = activating ? "Membership active. Activating party sync…"
				: "Membership active. " + (offer == MembershipOffer.PARTY ? "Return to your party." : offer.showsBenefitGrid() ? "Your benefits are ready." : "Continue, then send when you're ready.");
		}
		if (notice.isBlank() && account.status() == SharingAuthService.Status.SIGNED_IN
			&& !partyPowered() && account.patreonConnected() && !account.paid()) {
			status = com.wwaypoints.client.sharing.SharingMembershipStatus.description(account);
		}
		return status;
	}

	private SharingAuthService.Snapshot displayAccount() {
		return com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreview(auth.snapshot());
	}

	private boolean previewing() {
		return creditPreview != null || com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive();
	}
}
