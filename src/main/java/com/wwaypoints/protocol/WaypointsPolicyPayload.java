package com.wwaypoints.protocol;

//? if >=1.20.5 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
//?} else
//import net.minecraft.network.FriendlyByteBuf;
//? if >=1.20.3
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//? if >=1.21.11
import net.minecraft.resources.Identifier;
//? if <1.21.11
//import net.minecraft.resources.Identifier;

/** Server-to-client wWaypoints feature policy. */
public record WaypointsPolicyPayload(int protocolVersion, int disabledMask, boolean valid)
	//? if >=1.20.3
	implements CustomPacketPayload
{
	public static final int PROTOCOL_VERSION = 1;
	public static final
		//? if >=1.21.11
		Identifier
		//? if <1.21.11
		//Identifier
		CHANNEL = channel();

	private static
		//? if >=1.21.11
		Identifier
		//? if <1.21.11
		//Identifier
		channel() {
		//? if >=1.21.11
		return Identifier.fromNamespaceAndPath("wwaypoints", "policy");
		//? if >=1.21 && <1.21.11
		//return Identifier.fromNamespaceAndPath("wwaypoints", "policy");
		//? if <1.21
		//return new Identifier("wwaypoints", "policy");
	}

	//? if >=1.20.5 {
	public static final Type<WaypointsPolicyPayload> TYPE = new Type<>(CHANNEL);
	public static final StreamCodec<RegistryFriendlyByteBuf, WaypointsPolicyPayload> CODEC =
		new StreamCodec<>() {
			@Override
			public WaypointsPolicyPayload decode(RegistryFriendlyByteBuf buffer) {
				return decodePayload(buffer);
			}

			@Override
			public void encode(RegistryFriendlyByteBuf buffer, WaypointsPolicyPayload payload) {
				buffer.writeByte(payload.protocolVersion);
				buffer.writeVarInt(payload.disabledMask);
			}
		};
	//?}

	//? if <1.20.5
	//public static WaypointsPolicyPayload decode(FriendlyByteBuf buffer) { return decodePayload(buffer); }

	private static WaypointsPolicyPayload decodePayload(
		//? if >=1.20.5
		RegistryFriendlyByteBuf buffer
		//? if <1.20.5
		//FriendlyByteBuf buffer
	) {
		if (buffer.readableBytes() < 2) {
			buffer.skipBytes(buffer.readableBytes());
			return invalid();
		}
		try {
			int version = buffer.readUnsignedByte();
			int mask = buffer.readVarInt();
			boolean valid = mask >= 0;
			buffer.skipBytes(buffer.readableBytes());
			return new WaypointsPolicyPayload(version, valid ? mask : 0, valid);
		} catch (RuntimeException exception) {
			buffer.skipBytes(buffer.readableBytes());
			return invalid();
		}
	}

	public WaypointsPolicyPayload(int disabledMask) {
		this(PROTOCOL_VERSION, disabledMask, disabledMask >= 0);
	}

	private static WaypointsPolicyPayload invalid() {
		return new WaypointsPolicyPayload(0, 0, false);
	}

	//? if >=1.20.5 {
	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
	//?}

	//? if >=1.20.3 && <1.20.5 {
	/*@Override
	public void write(FriendlyByteBuf buffer) {
		buffer.writeByte(protocolVersion);
		buffer.writeVarInt(disabledMask);
	}

	@Override
	public Identifier id() {
		return CHANNEL;
	}
	*///?}
}
