package com.arlegendz.anchorcharge;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Press the key (default 3):
 *   tick 1: hotbar jumps to the ANCHOR slot + right click (place)
 *   tick 2: hotbar jumps to the GLOWSTONE slot + right click (charge x1)
 * Only 1 tick (0.05 s) between the two, and each slot is on screen for a frame, so you
 * can see the highlight move from the anchor slot to the glowstone slot.
 */
public class AnchorChargeClient implements ClientModInitializer {

    private KeyBinding runKey;

    private int step = 0; // 0 = idle, 1 = anchor slot + place, 2 = glowstone slot + charge
    private int anchorSlot = -1;
    private int glowSlot = -1;
    private BlockHitResult hit;
    private BlockPos anchorPos;
    private Direction side;

    @Override
    public void onInitializeClient() {
        runKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.anchorcharge.run",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_3,
                KeyBinding.Category.create(Identifier.of("anchorcharge", "general"))));

        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
    }

    private void onTick(MinecraftClient mc) {
        while (runKey.wasPressed()) {
            if (step == 0) start(mc);
        }
        if (step == 0) return;

        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            step = 0;
            return;
        }

        if (step == 1) {
            // slot -> anchor, then right click to place it
            mc.player.getInventory().setSelectedSlot(anchorSlot);
            ActionResult r = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            if (r.isAccepted()) mc.player.swingHand(Hand.MAIN_HAND);
            step = 2;
        } else if (step == 2) {
            // slot -> glowstone, then right click the anchor once to charge it
            step = 0;
            if (!mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)) return;
            mc.player.getInventory().setSelectedSlot(glowSlot);
            Vec3d pos = Vec3d.ofCenter(anchorPos).add(
                    side.getOffsetX() * 0.5, side.getOffsetY() * 0.5, side.getOffsetZ() * 0.5);
            BlockHitResult chargeHit = new BlockHitResult(pos, side, anchorPos, false);
            ActionResult r = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, chargeHit);
            if (r.isAccepted()) mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private void start(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) return;

        glowSlot = find(mc, Items.GLOWSTONE);
        anchorSlot = find(mc, Items.RESPAWN_ANCHOR);
        if (glowSlot < 0) return;

        BlockPos target = bhr.getBlockPos();
        boolean existing = mc.world.getBlockState(target).isOf(Blocks.RESPAWN_ANCHOR);
        if (!existing && anchorSlot < 0) return;

        hit = bhr;
        side = bhr.getSide();
        anchorPos = existing ? target : target.offset(side);
        step = existing ? 2 : 1; // already looking at an anchor? just charge it
    }

    private static int find(MinecraftClient mc, Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) return i;
        }
        return -1;
    }
}
