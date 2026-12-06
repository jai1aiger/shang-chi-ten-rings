package com.pedin.shangchitenrings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pedin.shangchitenrings.ability.GrapplePhysics;
import com.pedin.shangchitenrings.network.TenRingsStatePayload;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class WorldRingRenderer {
    private static final RenderStateDataKey<ExtractedWorldRings> WORLD_RINGS_KEY =
            RenderStateDataKey.create(() -> "shang_chi_ten_rings:world_rings");

    private static final class RingFormationData {
        int visualMode;
        int modeAgeTicks;
        int totalAvailable;
        double x;
        double y;
        double z;
        float bodyRot;
        float animTick;
        boolean crouching;
        boolean isLocalFirstPerson;
    }

    private static final class GrappleRenderData {
        Vec3 start;
        Vec3 end;
        int phase;
        float progress;
        int ringsCount;
        float animTick;
    }

    private static final class LeftTagRenderData {
        Vec3 pos;
        float animTick;
    }

    private static final class ExtractedWorldRings {
        final List<RingFormationData> formations = new ArrayList<>();
        final List<GrappleRenderData> grapples = new ArrayList<>();
        final List<LeftTagRenderData> leftTags = new ArrayList<>();
        final ItemStackRenderState ringItemState = new ItemStackRenderState();
    }

    private WorldRingRenderer() {}

    public static void register() {
        LevelExtractionEvents.END_EXTRACTION.register(ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                return;
            }
            float pt = ctx.deltaTracker().getGameTimeDeltaPartialTick(true);
            // Lazy allocation: zero heap objects created when no player has active formations/tethers
            ExtractedWorldRings extracted = null;
            boolean isFirstPerson = mc.options.getCameraType().isFirstPerson();

            for (AbstractClientPlayer player : mc.level.players()) {
                ClientRingStateStore.ClientEntry entry = ClientRingStateStore.get(player.getUUID());
                if (entry.awakened()) {
                    int mode = entry.visualMode();
                    if (mode == TenRingsStatePayload.MODE_DEFENSE_DOME
                            || mode == TenRingsStatePayload.MODE_GOD_DUST
                            || mode == TenRingsStatePayload.MODE_GOD_HALO) {
                        if (extracted == null) extracted = new ExtractedWorldRings();
                        RingFormationData d = new RingFormationData();
                        d.visualMode = mode;
                        d.modeAgeTicks = entry.modeAgeTicks();
                        d.totalAvailable = entry.totalAvailable();
                        Vec3 p = player.getPosition(pt);
                        d.x = p.x;
                        d.y = p.y;
                        d.z = p.z;
                        d.bodyRot = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
                        d.animTick = player.tickCount + pt;
                        d.crouching = player.isCrouching();
                        d.isLocalFirstPerson = (player == mc.player) && isFirstPerson;
                        extracted.formations.add(d);
                    }
                }

                ClientRingStateStore.GrappleEntry grapple = ClientRingStateStore.getGrapple(player.getUUID());
                if (grapple != null) {
                    if (grapple.rightActive()) {
                        if (extracted == null) extracted = new ExtractedWorldRings();
                        GrappleRenderData gd = new GrappleRenderData();
                        Vec3 p = player.getPosition(pt);
                        Vec3 look = player.getViewVector(pt);
                        Vec3 right = new Vec3(-look.z, 0.0D, look.x);
                        if (right.lengthSqr() > 1.0E-4D) right = right.normalize().scale(0.35D);
                        gd.start = p.add(0.0D, player.getBbHeight() * 0.65D, 0.0D).add(right);
                        gd.end = ShangChiTenRingsClient.resolveAnchor(mc, grapple, pt);
                        gd.phase = grapple.phase();
                        gd.progress = grapple.phaseProgress();
                        gd.ringsCount = Math.max(1, grapple.ringsCount());
                        gd.animTick = player.tickCount + pt;
                        extracted.grapples.add(gd);
                    }
                    if (grapple.leftTagEntityId() >= 0) {
                        Entity tagged = mc.level.getEntity(grapple.leftTagEntityId());
                        if (tagged != null && tagged.isAlive()) {
                            if (extracted == null) extracted = new ExtractedWorldRings();
                            LeftTagRenderData lt = new LeftTagRenderData();
                            lt.pos = tagged.getPosition(pt).add(0.0D, tagged.getBbHeight() * 0.52D, 0.0D);
                            lt.animTick = player.tickCount + pt;
                            extracted.leftTags.add(lt);
                        }
                    }
                }
            }

            if (extracted != null) {
                mc.getItemModelResolver().updateForNonLiving(
                        extracted.ringItemState,
                        TenRingsClientUtil.getSingleRingStack(),
                        ItemDisplayContext.FIXED,
                        mc.player
                );
                ctx.levelState().setData(WORLD_RINGS_KEY, extracted);
            }
        });

        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
            ExtractedWorldRings data = ctx.levelState().getData(WORLD_RINGS_KEY);
            if (data == null || data.ringItemState.isEmpty()) {
                return;
            }
            Vec3 cam = ctx.levelState().cameraRenderState.pos;
            PoseStack ps = ctx.poseStack();
            SubmitNodeCollector collector = ctx.submitNodeCollector();

            for (RingFormationData f : data.formations) {
                Vec3 relCenter = new Vec3(f.x - cam.x, f.y - cam.y, f.z - cam.z);

                if (f.visualMode == TenRingsStatePayload.MODE_DEFENSE_DOME) {
                    renderDefenseHalfCircle(ps, collector, data.ringItemState, relCenter, f.animTick, f.isLocalFirstPerson);
                } else if (f.visualMode == TenRingsStatePayload.MODE_GOD_DUST) {
                    renderGodDustAndAxis(ps, collector, data.ringItemState, relCenter, f.animTick, f.modeAgeTicks);
                } else if (f.visualMode == TenRingsStatePayload.MODE_GOD_HALO && !f.isLocalFirstPerson) {
                    renderGodBackHalo(ps, collector, data.ringItemState, relCenter, f.bodyRot, f.animTick, f.crouching, f.totalAvailable);
                }
            }

            for (GrappleRenderData gd : data.grapples) {
                renderGrappleChain(ps, collector, data.ringItemState,
                        gd.start.subtract(cam), gd.end.subtract(cam), gd.phase, gd.progress, gd.ringsCount, gd.animTick);
            }
            for (LeftTagRenderData lt : data.leftTags) {
                ps.pushPose();
                ps.translate(lt.pos.x - cam.x, lt.pos.y - cam.y, lt.pos.z - cam.z);
                ps.mulPose(Axis.YP.rotationDegrees((lt.animTick * 18.0F) % 360.0F));
                ps.scale(1.15F, 1.15F, 1.15F);
                data.ringItemState.submit(ps, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, 0);
                ps.popPose();
            }
        });
    }

    private static void renderDefenseHalfCircle(
            PoseStack ps,
            SubmitNodeCollector collector,
            ItemStackRenderState ringState,
            Vec3 relBase,
            float time,
            boolean isFirstPerson
    ) {
        float domeRadius = isFirstPerson ? 1.65F : 1.50F;
        float spinDeg = (time * 9.0F) % 360.0F;
        float spinRad = (float) Math.toRadians(spinDeg);

        SparkChainRenderer.drawHalfCircleDomeShell(collector, ps, relBase.add(0.0D, 0.45D, 0.0D), domeRadius, spinRad);

        for (int i = 0; i < 10; i++) {
            float u = i / 9.0F;
            float theta = spinRad + u * (float) Math.PI;
            float archY = 0.55F + 1.20F * Mth.sin(u * (float) Math.PI);
            float rScale = Mth.lerp(Mth.sin(u * (float) Math.PI), domeRadius, domeRadius * 0.72F);

            Vec3 pos = relBase.add(Mth.cos(theta) * rScale, archY, Mth.sin(theta) * rScale);

            ps.pushPose();
            ps.translate(pos.x, pos.y, pos.z);
            ps.mulPose(Axis.YP.rotationDegrees(-Mth.RAD_TO_DEG * theta + 90.0F));
            ps.mulPose(Axis.XP.rotationDegrees(68.0F));
            ps.mulPose(Axis.ZP.rotationDegrees(spinDeg * 1.4F));
            ps.scale(0.86F, 0.86F, 0.86F);
            ringState.submit(ps, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, 0);
            ps.popPose();
        }
    }

    private static void renderGodDustAndAxis(
            PoseStack ps,
            SubmitNodeCollector collector,
            ItemStackRenderState ringState,
            Vec3 relBase,
            float time,
            int modeAgeTicks
    ) {
        float converge = Mth.clamp((modeAgeTicks - 60.0F) / 35.0F, 0.0F, 1.0F);

        for (int i = 0; i < 10; i++) {
            float speed = Mth.lerp(converge, 15.0F + (i % 3) * 5.0F, 11.0F);
            float phase = (float) (i * 0.628318D + Math.toRadians(time * speed));

            float tiltX = Mth.lerp(converge, ((i * 37) % 180) - 90.0F, 18.0F);
            float tiltZ = Mth.lerp(converge, ((i * 53) % 140) - 70.0F, 0.0F);
            float radius = Mth.lerp(converge, 1.55F + (i % 3) * 0.24F, 1.75F);

            float radX = (float) Math.toRadians(tiltX);
            float radZ = (float) Math.toRadians(tiltZ);
            Vec3 local = new Vec3(Mth.cos(phase) * radius, 0.0D, Mth.sin(phase) * radius);
            double y1 = local.y * Math.cos(radZ) - local.x * Math.sin(radZ);
            double x1 = local.y * Math.sin(radZ) + local.x * Math.cos(radZ);
            double z1 = local.z;
            double y2 = y1 * Math.cos(radX) - z1 * Math.sin(radX);
            double z2 = y1 * Math.sin(radX) + z1 * Math.cos(radX);

            ps.pushPose();
            ps.translate(relBase.x + x1, relBase.y + 1.05D + y2, relBase.z + z2);
            ps.mulPose(Axis.XP.rotationDegrees(90.0F));
            ps.mulPose(Axis.YP.rotationDegrees(time * 22.0F + i * 36.0F));
            ps.scale(0.84F, 0.84F, 0.84F);
            ringState.submit(ps, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, 0);
            ps.popPose();
        }
    }

    private static void renderGodBackHalo(
            PoseStack ps,
            SubmitNodeCollector collector,
            ItemStackRenderState ringState,
            Vec3 relBase,
            float bodyRot,
            float time,
            boolean crouching,
            int totalAvailable
    ) {
        int haloCount = Math.min(10, Math.max(0, totalAvailable));
        if (haloCount == 0) {
            return;
        }
        // Exact Minecraft world-space forward/back vectors for +bodyRot so the halo stays LOCKED strictly behind the torso!
        double rad = Math.toRadians(bodyRot);
        Vec3 backDir = new Vec3(Math.sin(rad), 0.0D, -Math.cos(rad));
        Vec3 rightDir = new Vec3(-Math.cos(rad), 0.0D, -Math.sin(rad));

        float backY = crouching ? 0.72F : 0.96F;
        Vec3 haloCenter = relBase.add(backDir.scale(0.34D)).add(0.0D, backY, 0.0D);

        float haloAngleOffset = -(time * 2.0F) % 360.0F; // Slow clockwise rotation
        float haloRadius = 0.74F;

        for (int i = 0; i < haloCount; i++) {
            float theta = (float) Math.toRadians(i * 36.0F + haloAngleOffset);
            float localX = Mth.cos(theta) * haloRadius;
            float localY = Mth.sin(theta) * haloRadius;
            Vec3 ringPos = haloCenter.add(rightDir.scale(localX)).add(0.0D, localY, 0.0D);

            ps.pushPose();
            ps.translate(ringPos.x, ringPos.y, ringPos.z);
            ps.mulPose(Axis.YP.rotationDegrees(-bodyRot));
            ps.mulPose(Axis.XP.rotationDegrees(90.0F));
            ps.mulPose(Axis.YP.rotationDegrees((time * 4.0F + i * 36.0F) % 360.0F));
            ps.scale(0.60F, 0.60F, 0.60F);
            ringState.submit(ps, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, 0);
            ps.popPose();
        }
    }

    private static void renderGrappleChain(
            PoseStack ps,
            SubmitNodeCollector collector,
            ItemStackRenderState ringState,
            Vec3 start,
            Vec3 end,
            int phase,
            float progress,
            int ringsCount,
            float time
    ) {
        double ex = end.x;
        double ey = end.y;
        double ez = end.z;
        if (phase == GrapplePhysics.PHASE_SHOOT) {
            float t = 1.0F - (1.0F - progress) * (1.0F - progress);
            ex = Mth.lerp(t, start.x, end.x);
            ey = Mth.lerp(t, start.y, end.y);
            ez = Mth.lerp(t, start.z, end.z);
        } else if (phase == GrapplePhysics.PHASE_RETURN) {
            double arc = Math.sin(progress * Math.PI) * 0.45D;
            ex = Mth.lerp(progress, end.x, start.x);
            ey = Mth.lerp(progress, end.y, start.y) + arc;
            ez = Mth.lerp(progress, end.z, start.z);
        }

        double dx = ex - start.x;
        double dy = ey - start.y;
        double dz = ez - start.z;
        float yawDeg = (float) Math.toDegrees(Math.atan2(-dx, dz));

        // 5m = 1 ring at object (1.0); 10m = 1 in middle of air (0.5) + 1 at object (1.0); up to 10 rings bridging
        for (int i = 1; i <= ringsCount; i++) {
            float frac = (float) i / (float) ringsCount;
            double px = start.x + dx * frac;
            double py = start.y + dy * frac;
            double pz = start.z + dz * frac;

            ps.pushPose();
            ps.translate(px, py, pz);
            ps.mulPose(Axis.YP.rotationDegrees(-yawDeg));
            if (i == ringsCount) {
                ps.mulPose(Axis.XP.rotationDegrees(90.0F));
                ps.mulPose(Axis.YP.rotationDegrees((time * 12.0F) % 360.0F));
            } else {
                ps.mulPose(Axis.ZP.rotationDegrees(90.0F));
                ps.mulPose(Axis.YP.rotationDegrees((time * 24.0F + i * 35.0F) % 360.0F));
            }
            ps.scale(0.90F, 0.90F, 0.90F);
            ringState.submit(ps, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY, 0);
            ps.popPose();
        }
    }
}
