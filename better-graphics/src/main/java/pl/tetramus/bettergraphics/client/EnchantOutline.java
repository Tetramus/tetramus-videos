package pl.tetramus.bettergraphics.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemDisplayContext;
import pl.tetramus.bettergraphics.BetterGraphics;
import pl.tetramus.bettergraphics.core.EnchantStyle;

/**
 * Draws flat-coloured copies of an item, nudged sideways and thinner than the item itself, so only a rim shows.
 * Uses the normal depth test: outlines are never visible through walls.
 */
public final class EnchantOutline {
    private static final EnchantStyle STYLE = new EnchantStyle(0xC77DFF, 0xFFE28A, 0.35, 0.45);
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.OUTLINE_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(BetterGraphics.ID, "pipeline/item_outline"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withCull(false)
            .build();
    private static final Function<Identifier, RenderType> TYPE = Util.memoize(texture -> RenderType.create(
            "bettergraphics_item_outline", RenderSetup.builder(PIPELINE).withTexture("Sampler0", texture).createRenderSetup()));

    private EnchantOutline() {}

    public static void submit(PoseStack stack, SubmitNodeCollector out, ItemDisplayContext context, ItemQuads quads) {
        if (!Settings.get().enchants || context == ItemDisplayContext.GUI || context == ItemDisplayContext.HEAD || quads.all().isEmpty()) return;
        double time = System.nanoTime() / 1e9;
        int color = 0xFF000000 | STYLE.color(time);
        float d = (float) STYLE.outlineWidth(time) / 16;
        Identifier texture = quads.all().getFirst().materialInfo().sprite().atlasLocation();
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI / 4 * i;
            stack.pushPose();
            stack.translate((float) Math.cos(angle) * d, (float) Math.sin(angle) * d, 0.25F);
            stack.scale(1, 1, 0.5F);
            out.submitCustomGeometry(stack, TYPE.apply(texture), (pose, buffer) -> {
                QuadInstance instance = new QuadInstance();
                instance.setColor(color);
                for (BakedQuad quad : quads.all()) buffer.putBakedQuad(pose, quad, instance);
            });
            stack.popPose();
        }
    }
}
