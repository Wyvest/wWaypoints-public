package com.wwaypoints.client.sharing;
import com.google.gson.JsonParser;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UnlimitedSharingPolicyTest {
    @Test void missingAndMalformedPolicyFailClosed() {
        for (String json : new String[]{"{}", "{\"unlimited_sharing_active\":true}",
            "{\"unlimited_sharing_enabled\":true,\"unlimited_sharing_active\":true,\"unlimited_sharing_expires_on\":\"bad\"}"})
            assertFalse(SharingCreditPolicy.unlimited(JsonParser.parseString(json).getAsJsonObject(), Instant.now()));
    }
    @Test void trialEndsAtTorontoMidnightAndOverridesOnlyQuoteCost() {
        var value = JsonParser.parseString("{\"unlimited_sharing_enabled\":true,\"unlimited_sharing_active\":true,\"unlimited_sharing_expires_on\":\"2027-01-01\",\"credits_enabled\":true,\"credits_required\":5,\"balance\":0,\"accepting\":false,\"expires_at\":\"\"}").getAsJsonObject();
        assertTrue(SharingCreditPolicy.unlimited(value, Instant.parse("2027-01-01T04:59:59Z")));
        assertFalse(SharingCreditPolicy.unlimited(value, Instant.parse("2027-01-01T05:00:00Z")));
        value.addProperty("unlimited_sharing_expires_on", "2099-01-01");
        var quote = SharingApiClient.parseCreditQuote(value);
        assertEquals(0, quote.creditsRequired());
        assertEquals(0, quote.balance());
        assertFalse(quote.accepting());
        assertTrue(quote.creditsEnabled());
        value.addProperty("unlimited_sharing_active", false);
        assertEquals(5, SharingApiClient.parseCreditQuote(value).creditsRequired());
    }
}
