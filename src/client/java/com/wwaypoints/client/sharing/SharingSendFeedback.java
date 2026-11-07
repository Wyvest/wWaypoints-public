package com.wwaypoints.client.sharing;

/** Wallet details belong only to senders using free access. */
final class SharingSendFeedback {
	private SharingSendFeedback() { }

	static String receipt(SharingApiClient.SendReceipt receipt, boolean paidSender) {
		return SharingCreditPolicy.unlimited() ? "Sent during the free sharing trial. No credits used." : paidSender || !receipt.creditsEnabled() ? "" : "Balance: " + receipt.balance() + " credits (last send used " + receipt.creditsSpent() + ").";
	}
}
