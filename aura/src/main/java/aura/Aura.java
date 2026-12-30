package aura;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class Aura implements ClientModInitializer {
    // config
    private static final int     kToggleKey  = GLFW.GLFW_KEY_R;
    private static final double  kRange      = 3.0;   // blocks, vanilla reach
    private static final float   kMaxTurn    = 25.0F; // degrees per tick
    private static final float   kHitAngle   = 10.0F; // attack only when aimed this close
    private static final boolean kTeamCheck  = true;

    private boolean enabled;     // off on launch
    private boolean keyWasDown;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient mc) {
        ClientPlayerEntity self = mc.player;
        if (self == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.currentScreen != null) return;

        boolean down = GLFW.glfwGetKey(mc.getWindow().getHandle(), kToggleKey) == GLFW.GLFW_PRESS;
        if (down && !keyWasDown) {
            enabled = !enabled;
            self.sendMessage(Text.literal("Aura: " + (enabled ? "ON" : "OFF")), true);
        }
        keyWasDown = down;
        if (!enabled || !self.isAlive() || self.isSpectator() || self.isUsingItem()) return;

        PlayerEntity target = null;
        double best = kRange * kRange;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == self || !p.isAlive() || p.isSpectator() || p.isInvisible()) continue;
            if (kTeamCheck && self.isTeammate(p)) continue;
            // distance from eyes to the closest point of the hitbox
            double d = p.getBoundingBox().squaredMagnitude(self.getEyePos());
            if (d <= best && self.canSee(p)) {
                best = d;
                target = p;
            }
        }
        if (target == null) return;

        Vec3d diff = target.getBoundingBox().getCenter().subtract(self.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(diff.y, Math.hypot(diff.x, diff.z)));
        float dYaw = MathHelper.wrapDegrees(yaw - self.getYaw());
        float dPitch = pitch - self.getPitch();
        self.setYaw(self.getYaw() + MathHelper.clamp(dYaw, -kMaxTurn, kMaxTurn));
        self.setPitch(self.getPitch() + MathHelper.clamp(dPitch, -kMaxTurn, kMaxTurn));

        if (Math.abs(dYaw) > kHitAngle || Math.abs(dPitch) > kHitAngle) return;
        if (self.getAttackCooldownProgress(0.0F) < 1.0F) return;
        mc.interactionManager.attackEntity(self, target);
        self.swingHand(Hand.MAIN_HAND);
    }
}
