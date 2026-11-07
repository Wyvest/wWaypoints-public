package com.wwaypoints.client.sharing;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SharingApiClientTest {
	@Test void cloudManagementKeepsTheAuthoritativeOwnershipLimit() {
		JsonObject response = new JsonObject();
		assertEquals(1, SharingApiClient.parseCloudFolderListing(response).limit());
		for (int limit : new int[]{1, 10}) {
			response.addProperty("limit", limit);
			assertEquals(limit, SharingApiClient.parseCloudFolderListing(response).limit());
			assertTrue(SharingApiClient.parseCloudFolderListing(response).folders().isEmpty());
		}
		for (double invalid : new double[]{0, 11, 1.5}) {
			response.addProperty("limit", invalid);
			assertThrows(RuntimeException.class, () -> SharingApiClient.parseCloudFolderListing(response));
		}
	}

	@Test void creditQuotesRequireAuthoritativeNonnegativeFields() {
		JsonObject quote = new JsonObject();
		assertThrows(RuntimeException.class, () -> SharingApiClient.parseCreditQuote(quote));
		quote.addProperty("credits_required", 4);
		quote.addProperty("balance", 10);
		quote.addProperty("accepting", false);
		var parsed = SharingApiClient.parseCreditQuote(quote);
		assertEquals(4, parsed.creditsRequired());
		assertEquals(10, parsed.balance());
		assertFalse(parsed.accepting());
		quote.addProperty("balance", -1);
		assertThrows(IllegalArgumentException.class, () -> SharingApiClient.parseCreditQuote(quote));
		quote.addProperty("balance", 4_000_000_000L);
		assertEquals(4_000_000_000L, SharingApiClient.parseCreditQuote(quote).balance());
		quote.addProperty("balance", new java.math.BigInteger("9223372036854775808"));
		assertThrows(ArithmeticException.class, () -> SharingApiClient.parseCreditQuote(quote));
		quote.addProperty("balance", 1.5);
		assertThrows(ArithmeticException.class, () -> SharingApiClient.parseCreditQuote(quote));
	}

	@Test void quotePayloadFreezesSnapshotAndContainsNoImplicitCreditConsent() {
		JsonObject snapshot = new JsonObject();
		snapshot.add("items", new JsonArray());
		var context = new SharingWorldContext("server", "world", "dimension", "instance", List.of("Friend"));
		JsonObject body = SharingApiClient.oneTimeBody(context, "Friend", snapshot);
		snapshot.addProperty("changed", true);
		assertFalse(body.getAsJsonObject("waypoint").has("changed"));
		assertEquals("Friend", body.get("target_username").getAsString());
		assertFalse(body.has("use_credits"));
		assertFalse(body.has("request_id"));
	}
	@Test void partyMemberMutationsUseTheBackendTargetUsernameContract() {
		JsonObject body = SharingApiClient.partyTargetBody("party-id", "Target");
		assertEquals("party-id", body.get("party_id").getAsString());
		assertEquals("Target", body.get("target_username").getAsString());
		assertFalse(body.has("username"));
	}
	@Test void sharedFolderPermissionsAreExplicitAndOwnersAlwaysEdit() {
		JsonObject response = folderResponse();
		assertFalse(SharingApiClient.parseFolder(response).canEdit());
		response.addProperty("can_edit", true);
		assertTrue(SharingApiClient.parseFolder(response).canEdit());
		JsonObject permissions = new JsonObject();
		permissions.addProperty("Guest", false);
		response.add("member_permissions", permissions);
		assertEquals(Boolean.FALSE, SharingApiClient.parseFolder(response).memberPermissions().get("Guest"));
		response.addProperty("owned", true);
		response.addProperty("can_edit", false);
		assertTrue(SharingApiClient.parseFolder(response).canEdit());
	}
	@Test void sharingResponsesRetainVerifiedSkinIdentities() {
		JsonObject response = folderResponse();
		response.addProperty("owner", "Host");
		response.addProperty("owner_uuid", "00112233445566778899aabbccddeeff");
		JsonObject uuids = new JsonObject();
		uuids.addProperty("Guest", "ffeeddccbbaa99887766554433221100");
		response.add("member_uuids", uuids);
		var folder = SharingApiClient.parseFolder(response);
		var party = SharingApiClient.parseParty(response);
		assertEquals("00112233445566778899aabbccddeeff", folder.ownerUuid());
		assertEquals("ffeeddccbbaa99887766554433221100", folder.memberUuids().get("Guest"));
		assertEquals(folder.ownerUuid(), party.ownerUuid());
		assertEquals(folder.memberUuids(), party.memberUuids());
	}
	@Test
	void cloudMetadataKeepsWorldIdentityWithoutWaypointPayloads() {
		JsonObject response = new JsonObject();
		response.add("folders", JsonNull.INSTANCE);
		assertTrue(SharingApiClient.parseCloudFolders(response).isEmpty());
		JsonArray folders = new JsonArray();
		JsonObject folder = new JsonObject();
		folder.addProperty("folder_id", "owned-id");
		folder.addProperty("name", "Island");
		folder.addProperty("server_key", "network");
		folder.addProperty("world_key", "island-one");
		folder.addProperty("dimension_key", "minecraft:overworld");
		folders.add(folder);
		response.add("folders", folders);
		var result = SharingApiClient.parseCloudFolders(response);
		assertEquals(1, result.size());
		assertEquals("owned-id", result.get(0).remoteId());
		assertEquals("island-one", result.get(0).worldKey());
		assertEquals("network", result.get(0).serverKey());
	}

	@Test
	void hostOnlyPartyResponseRetainsMembershipWithNullMembers() {
		// Go serializes the nil guest slice as null, including immediately after creation.
		JsonObject response = folderResponse();
		response.addProperty("party_id", "existing-party");
		response.addProperty("owner", "Host");
		response.addProperty("owned", true);
		response.addProperty("status", "active");
		response.add("members", JsonNull.INSTANCE);

		var party = SharingApiClient.parseParty(response);
		assertEquals("existing-party", party.partyId());
		assertTrue(party.owned());
		assertEquals("active", party.status());
		assertEquals(List.of(), party.members());
		assertSame(response.get("folder"), party.folder());
	}

	@Test
	void emptyAndPopulatedRostersWorkForPartyAndDurableFolders() {
		JsonObject response = folderResponse();
		assertEquals(List.of(), SharingApiClient.parseParty(response).members());
		assertEquals(List.of(), SharingApiClient.parseFolder(response).members());
		response.add("members", JsonNull.INSTANCE);
		assertEquals(List.of(), SharingApiClient.parseFolder(response).members());
		JsonArray members = new JsonArray();
		response.add("members", members);
		assertEquals(List.of(), SharingApiClient.parseParty(response).members());
		assertEquals(List.of(), SharingApiClient.parseFolder(response).members());
		members.add("Guest");
		assertEquals(List.of("Guest"), SharingApiClient.parseParty(response).members());
		assertEquals(List.of("Guest"), SharingApiClient.parseFolder(response).members());
	}

	private static JsonObject folderResponse() {
		JsonObject response = new JsonObject();
		response.addProperty("revision", 1);
		response.add("folder", new JsonObject());
		return response;
	}
}
