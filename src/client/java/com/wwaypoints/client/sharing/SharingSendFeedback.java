package com.wwaypoints.client.sharing;

/** Wallet details belong only to senders using free access. */
final class SharingSendFeedback {
	private SharingSendFeedback() { }

	static String receipt(SharingApiClient.SendReceipt receipt, boolean paidSender) {
		return paidSender || !receipt.creditsEnabled() ? "" : "Balance: " + receipt.balance() + " credits (last send used " + receipt.creditsSpent() + ").";
	}
}
