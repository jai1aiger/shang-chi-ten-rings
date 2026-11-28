package com.pedin.shangchitenrings.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;

public class LaunchedRingRenderState extends EntityRenderState {
    public int mode;
    public float spinDeg;
    public float yRot;
    public final ItemStackRenderState ringState = new ItemStackRenderState();
}
