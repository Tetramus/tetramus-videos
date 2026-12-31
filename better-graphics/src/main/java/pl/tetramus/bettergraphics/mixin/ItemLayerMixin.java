package pl.tetramus.bettergraphics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import pl.tetramus.bettergraphics.client.EnchantOutline;

@Mixin(ItemStackRenderState.LayerRenderState.class)
abstract class ItemLayerMixin {
    @Redirect(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitItem(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;III[ILnet/minecraft/client/resources/model/geometry/ItemQuads;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V"))
    private void bettergraphics$outline(SubmitNodeCollector out, PoseStack stack, ItemDisplayContext context, int light, int overlay,
                                        int outline, int[] tints, ItemQuads quads, ItemStackRenderState.FoilType foil) {
        out.submitItem(stack, context, light, overlay, outline, tints, quads, foil);
        if (foil != ItemStackRenderState.FoilType.NONE) EnchantOutline.submit(stack, out, context, quads);
    }
}
