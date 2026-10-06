//? if forge && =1.20.1 {
/*package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

class LegacyNeoForgeCompatibilityTest {
    @Test
    void loaderIdentityUsesTheNativeForgeGroupRatherThanItsSharedModId() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
                "com/wwaypoints/client/compat/LoaderPlatform.class")) {
            ClassNode owner = new ClassNode(Opcodes.ASM9);
            new ClassReader(input).accept(owner, ClassReader.SKIP_DEBUG);
            var method = owner.methods.stream().filter(item -> item.name.equals("loaderName"))
                .findFirst().orElseThrow();
            boolean readsNativeGroup = false;
            boolean recognizesNeoGroup = false;
            boolean reportsNeo = false;
            boolean reportsForge = false;
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call
                        && call.owner.equals("net/minecraftforge/versions/forge/ForgeVersion")
                        && call.name.equals("getGroup")) readsNativeGroup = true;
                if (instruction instanceof LdcInsnNode constant) {
                    recognizesNeoGroup |= "net.neoforged".equals(constant.cst);
                    reportsNeo |= "neoforge".equals(constant.cst);
                    reportsForge |= "forge".equals(constant.cst);
                }
            }
            assertTrue(readsNativeGroup && recognizesNeoGroup && reportsNeo && reportsForge,
                "Forge and NeoForge 1.20.1 share mod ID forge; identify the native Maven group");
        }
    }
}
*///?}
