package com.pedin.shangchitenrings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class SparkChainRenderer {
    private SparkChainRenderer() {}

    /**
     * Renders a semi-visible translucent glowing cyan half-circle dome barrier arc around the player for Defense Mode.
     */
    public static void drawHalfCircleDomeShell(
            SubmitNodeCollector collector,
            PoseStack poseStack,
            Vec3 center,
            float radius,
            float spinRad
    ) {
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
            Matrix4f mat = pose.pose();
            int azSteps = 14;
            int elSteps = 5;
            float azStart = spinRad;
            float azSpan = (float) Math.PI;

            for (int e = 0; e < elSteps; e++) {
                float el0 = (float) (e * (Math.PI * 0.45D / elSteps));
                float el1 = (float) ((e + 1) * (Math.PI * 0.45D / elSteps));
                float r0 = radius * Mth.cos(el0);
                float y0 = radius * Mth.sin(el0);
                float r1 = radius * Mth.cos(el1);
                float y1 = radius * Mth.sin(el1);

                for (int a = 0; a < azSteps; a++) {
                    float a0 = azStart + (azSpan * a) / azSteps;
                    float a1 = azStart + (azSpan * (a + 1)) / azSteps;

                    float edgeFade = Mth.sin((float) Math.PI * ((a + 0.5F) / azSteps));
                    int alpha = Math.max(12, Math.min(85, (int) (78.0F * edgeFade * (1.0F - (float) e / (elSteps + 1)))));

                    float x00 = (float) center.x + Mth.cos(a0) * r0;
                    float y00 = (float) center.y + y0;
                    float z00 = (float) center.z + Mth.sin(a0) * r0;

                    float x10 = (float) center.x + Mth.cos(a1) * r0;
                    float z10 = (float) center.z + Mth.sin(a1) * r0;

                    float x11 = (float) center.x + Mth.cos(a1) * r1;
                    float y11 = (float) center.y + y1;
                    float z11 = (float) center.z + Mth.sin(a1) * r1;

                    float x01 = (float) center.x + Mth.cos(a0) * r1;
                    float z01 = (float) center.z + Mth.sin(a0) * r1;

                    vc.addVertex(mat, x00, y00, z00).setColor(45, 225, 255, alpha);
                    vc.addVertex(mat, x10, y00, z10).setColor(45, 225, 255, alpha);
                    vc.addVertex(mat, x11, y11, z11).setColor(95, 240, 255, alpha / 2);
                    vc.addVertex(mat, x01, y11, z01).setColor(95, 240, 255, alpha / 2);
                }
            }
        });
    }
}
