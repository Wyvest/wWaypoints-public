package com.wwaypoints.client.sharing;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.TextElement;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class SharedFolderOutgoingAppearanceTest {
    @Test
    void legacyOwnedFolderUpdateRetainsSenderLabelAndExactBlockProperties() {
        WaypointManager sender = new WaypointManager();
        Waypoint folder = sender.createEmptyFolder("Shared", 0x55AAFF);
        Waypoint member = sender.createWaypointWithId("member", BlockPos.ZERO, "Shared", 0x55AAFF,
            "minecraft:stone", false, Waypoint.Type.NORMAL);
        sender.addMemberToFolder(folder, member);
        LabelComposition composition = new LabelComposition();
        composition.text = new TextElement();
        composition.text.scale = 2.5f;
        member.setLabelType(Waypoint.LabelType.STYLIST);
        member.setLabelComposition(composition);
        member.setFillOpacityPercentOverride(37);
        var legacy = WaypointSharingCodec.snapshotFolder(sender, folder.getId(), WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS);

        var update = WaypointSharingCodec.snapshotFolderUpdate(sender, folder.getId(), true, legacy);
        assertEquals(WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE, WaypointSharingCodec.appearancePolicy(update));
        WaypointManager recipient = new WaypointManager();
        WaypointSharingCodec.replaceSharedFolder(recipient, null, update);
        Waypoint received = recipient.getById(member.getId());
        assertNotNull(received.getLabelComposition());
        assertEquals(2.5f, received.getLabelComposition().text.scale);
        assertEquals(37, received.getFillOpacityPercentOverride());
        assertSame(composition, member.getLabelComposition());
        assertEquals(WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS, WaypointSharingCodec.appearancePolicy(legacy));
    }

    @Test
    void guestsKeepLegacyPolicyAndModernSnapshotsDoNotGetRewritten() {
        WaypointManager manager = new WaypointManager();
        Waypoint folder = manager.createEmptyFolder("Shared", 0x55AAFF);
        var legacy = WaypointSharingCodec.snapshotFolder(manager, folder.getId(), WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS);
        var modern = WaypointSharingCodec.snapshotFolder(manager, folder.getId());

        assertSame(legacy, WaypointSharingCodec.snapshotFolderUpdate(manager, folder.getId(), false, legacy));
        assertSame(modern, WaypointSharingCodec.snapshotFolderUpdate(manager, folder.getId(), true, modern));
        assertSame(modern, WaypointSharingCodec.snapshotFolderUpdate(manager, folder.getId(), false, modern));
    }
}
