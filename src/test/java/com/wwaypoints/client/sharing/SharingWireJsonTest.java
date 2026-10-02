package com.wwaypoints.client.sharing;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SharingWireJsonTest {
	@Test void floatComparisonUsesTheSentDecimalWithoutRoundingAChangedValue() {
		assertTrue(SharingWireJson.equivalent(new JsonPrimitive(204.70587f), JsonParser.parseString("204.70587")));
		assertFalse(SharingWireJson.equivalent(new JsonPrimitive(204.70587f), JsonParser.parseString("204.70587000001")));
		assertFalse(SharingWireJson.equivalent(new JsonPrimitive(217.21154f), JsonParser.parseString("204.70587")));
	}

	@Test void distinctLargeIntegersCannotCollapseThroughDoubleOrLongConversion() {
		assertFalse(SharingWireJson.equivalent(JsonParser.parseString("9007199254740992"), JsonParser.parseString("9007199254740993")));
		assertFalse(SharingWireJson.equivalent(JsonParser.parseString("18446744073709551616"), JsonParser.parseString("0")));
		assertTrue(SharingWireJson.equivalent(JsonParser.parseString("9007199254740993"), JsonParser.parseString("9007199254740993.0")));
	}

	@Test void objectOrderIsIrrelevantButOpaqueStringsArrayOrderAndMissingFieldsRemainExact() {
		assertTrue(SharingWireJson.equivalent(JsonParser.parseString("{\"id\":\"001\",\"x\":1}"), JsonParser.parseString("{\"x\":1.0,\"id\":\"001\"}")));
		assertFalse(SharingWireJson.equivalent(JsonParser.parseString("\"001\""), JsonParser.parseString("\"1\"")));
		assertFalse(SharingWireJson.equivalent(JsonParser.parseString("[1,2]"), JsonParser.parseString("[2,1]")));
		assertFalse(SharingWireJson.equivalent(JsonParser.parseString("{}"), JsonParser.parseString("{\"x\":null}")));
	}
}
