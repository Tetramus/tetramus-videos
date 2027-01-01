package pl.tetramus.bettergraphics.client.hands;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pl.tetramus.bettergraphics.client.EnchantEffects;
import pl.tetramus.bettergraphics.client.Settings;
import pl.tetramus.bettergraphics.core.Maths;

/** The item floats above the open book between three rune circles, one for each offer. */
final class EnchantingScene extends Scene {
    private static final double SHOW = 1.6;
    private static final double[][] CIRCLES = {{-0.5, 1.42}, {0, 1.83}, {0.5, 1.42}};
    private double done = -10;
    private boolean enchanted = true;
    /** Pitches of a major chord, from the base note to the octave. */
    private static final double[] NOTES = {0.9, 1.134, 1.348, 1.8};
    private int note = NOTES.length;
    private int items = -1, lapis = -1, circled = -1;

    /** The book turns towards the player, so the camera comes from there too. */
    EnchantingScene(LocalPlayer player, BlockPos pos) { super(pos, towards(player, pos)); }

    private static Vec3 towards(LocalPlayer player, BlockPos pos) {
        Vec3 to = player.position().subtract(Vec3.atBottomCenterOf(pos)).multiply(1, 0, 1);
        return to.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : to.normalize();
    }

    private EnchantmentMenu menu() { return (EnchantmentMenu) screen.getMenu(); }

    /** The game closes the book when the player is three blocks away, which is still within reach of the table. */
    @Override
    void afterTick() {
        if (!(mc.level.getBlockEntity(pos) instanceof EnchantingTableBlockEntity book)) return;
        book.open = Math.min(1, book.oOpen + 0.1F);
        book.tRot = (float) Math.atan2(front.z, front.x);
    }

    @Override double[] view() { return new double[] {0, 1.72, 1.42, 0, 1.28, 0}; }

    @Override
    List<Spot> spots() {
        List<Spot> spots = new ArrayList<>();
        spots.add(Spot.slot(slot(0), at(0, 1.33, 0.05), right, Brush.UP, 0.17, "enchant.input"));
        spots.add(Spot.slot(slot(1), at(0.36, 0.8, 0.36), right, front.scale(-0.7).add(0, 0.714, 0), 0.12, "enchant.lapis"));
        for (int i = 0; i < 3; i++) if (menu().costs[i] > 0) spots.add(Spot.option(i, at(CIRCLES[i][0], CIRCLES[i][1], 0), right, Brush.UP, 0.17));
        return spots;
    }

    private boolean affordable(int i) {
        return menu().enchantClue[i] != -1 && (mc.player.hasInfiniteMaterials() || menu().getGoldCount() > i && mc.player.experienceLevel >= menu().costs[i]);
    }

    @Override
    void draw(Brush b, @Nullable Spot hover) {
        double age = b.time - done;
        int over = hover == null ? -1 : hover.option();
        if (over >= 0 && over != circled && affordable(over)) sound("enchant_hover", 0.4, NOTES[over]);
        circled = over;
        // Crystal notes climb while the spell bursts; the game itself adds its own sound of the table.
        while (note < NOTES.length && age >= 0.1 + note * 0.13) sound("enchant_note", 0.55 + note * 0.07, NOTES[note++]);
        EnchantmentNames.getInstance().initSeed(menu().getEnchantmentSeed());
        var names = new ArrayList<net.minecraft.util.FormattedCharSequence>();
        for (int i = 0; i < 3; i++) names.add(Language.getInstance().getVisualOrder(EnchantmentNames.getInstance().getRandomName(mc.font, 70)));
        for (Spot s : spots()) {
            if (s.option() >= 0) {
                circle(b, s, s.same(hover), names.get(s.option()));
            } else if (s.slot() == slot(1)) {
                outline(b, s, hover);
                item(b, s, 0.17, hover);
                if (!s.slot().hasItem()) b.glow(Brush.RUNE, s.at().add(s.normal().scale(0.01)), s.right(), s.up(), 0.09, 0.09, 0xB05A8CFF);
            } else if (s.slot().hasItem()) {
                boolean busy = age < SHOW;
                double turn = busy ? age * 9 * Math.pow(1 - age / SHOW, 1.5) : Math.sin(b.time * 0.9) * 0.5, fresh = screen.fresh(s.slot());
                Vec3 r = right.scale(Math.cos(turn)).add(front.scale(Math.sin(turn)));
                Vec3 at = s.at().add(0, 0.02 * Math.sin(b.time * 1.8) + fresh * 0.2 + (busy ? 0.1 * Math.sin(Math.PI * age / SHOW) : 0), 0);
                b.item(s.slot().getItem(), at, r, Brush.UP, s.same(hover) ? 0.4 : 0.35);
            } else {
                double pulse = 0.5 + 0.5 * Math.sin(b.time * 2.5);
                b.glow(Brush.RUNE, s.at(), b.camRight, b.camUp, 0.13, 0.13, (s.same(hover) ? 0xC0 : 0x38 + (int) (pulse * 40)) << 24 | 0xC08CFF);
            }
        }
        if (age < SHOW && Settings.get().burst) {
            beam(b, age);
            sparks(b, age);
        }
    }

    private void circle(Brush b, Spot s, boolean hovered, net.minecraft.util.FormattedCharSequence runes) {
        int i = s.option();
        boolean ok = affordable(i);
        double size = hovered && ok ? 0.205 : 0.17, bob = 0.012 * Math.sin(b.time * 1.7 + i * 2);
        double a = b.time * (hovered ? 1.6 : 0.35) * (i % 2 == 0 ? 1 : -1);
        Vec3 at = s.at().add(0, bob, 0), r = b.camRight, u = b.camUp;
        Vec3 rr = r.scale(Math.cos(a)).add(u.scale(Math.sin(a))), uu = u.scale(Math.cos(a)).subtract(r.scale(Math.sin(a)));
        int color = ok ? hovered ? 0xE6A8FF : 0xA24BFF : 0x6E6480;
        b.glow(Brush.DISC, at.add(b.camBack.scale(-0.02)), r, u, size, size, (ok ? 0xA8 : 0x88) << 24 | (ok ? hovered ? 0x5A2A90 : 0x2A1048 : 0x1C1824));
        b.glow(Brush.RUNE, at.add(b.camBack.scale(-0.01)), rr, uu, size * 1.05, size * 1.05, (ok ? 0x40 : 0x20) << 24 | color);
        b.glow(Brush.RUNE, at, rr, uu, size, size, (ok ? 0xF0 : 0x90) << 24 | color);
        b.centred(Component.literal(Integer.toString(i + 1)), at.add(b.camBack.scale(0.01)), r, u, size * 0.062, ok ? 0xFFFFF0FF : 0xFFA9A1B8);
        b.centred(runes, at.subtract(u.scale(size + 0.045)), r, u, 0.0042, ok ? hovered ? 0xFFFFF2A8 : 0xFFD6A6FF : 0xFF8F869E);
        b.centred(Component.literal(Integer.toString(menu().costs[i])), at.subtract(u.scale(size + 0.1)), r, u, 0.0065, ok ? 0xFF80FF20 : 0xFF6E8F4E);
    }

    private void beam(Brush b, double age) {
        double fade = Maths.clamp01((SHOW - age) / 0.6) * Maths.clamp01(age / 0.1), wide = 0.05 + 0.05 * Math.exp(-age * 4);
        Vec3 r = b.camRight, base = at(0, 1.9, 0);
        b.glow(EnchantEffects.WHITE, base, r, Brush.UP, wide * 2.4, 1.1, (int) (50 * fade) << 24 | 0xB040FF);
        b.glow(EnchantEffects.WHITE, base, r, Brush.UP, wide * 1.4, 1.1, (int) (90 * fade) << 24 | 0xC46BFF);
        b.glow(EnchantEffects.WHITE, base, r, Brush.UP, wide * 0.5, 1.1, (int) (190 * fade) << 24 | 0xF6E0FF);
        for (int i = 0; i < 3; i++) {
            double t = Maths.clamp01((age - i * 0.14) / 0.9);
            if (t > 0 && t < 1) b.glow(Brush.RUNE, at(0, 1.33, 0.05), r, b.camUp, 0.15 + t * 0.75, 0.15 + t * 0.75, (int) (200 * (1 - t)) << 24 | 0xC77BFF);
        }
    }

    /** Sparks that spiral up around the item. */
    private void sparks(Brush b, double age) {
        for (int i = 0; i < 34; i++) {
            double t = (age - i * 0.022) / 0.85;
            if (t <= 0 || t >= 1) continue;
            double a = i * 2.4 + t * 5, radius = 0.1 + 0.32 * Math.sqrt(t) * (0.6 + i % 5 * 0.12), y = 1.1 + t * (0.5 + i % 7 * 0.08);
            double size = 0.028 * (1 - t) * (1 + i % 3 * 0.4);
            b.glow(EnchantEffects.STAR, at(Math.cos(a) * radius, y, Math.sin(a) * radius), b.camRight, b.camUp, size, size,
                    (int) (255 * (1 - t * t)) << 24 | (i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? 0xE29BFF : 0x9B6BFF));
        }
    }

    @Override
    void tick() {
        ItemStack stack = slot(0).getItem();
        boolean now = stack.isEmpty() || EnchantmentHelper.hasAnyEnchantments(stack);
        if (now && !enchanted && !stack.isEmpty()) {
            done = Util.getNanos() / 1e9;
            sound("enchant_done", 0.8, 1);
            note = 0;
        }
        int count = stack.getCount(), gems = slot(1).getItem().getCount();
        if (items == 0 && count > 0) sound("enchant_place", 0.7, 1);
        if (lapis >= 0 && gems > lapis) sound("enchant_lapis", 0.6, 1);
        items = count;
        lapis = gems;
        enchanted = now;
    }

    @Override
    double embrace() {
        double age = Util.getNanos() / 1e9 - done;
        return age < SHOW ? Maths.smoothstep(age / 0.18) * Maths.smoothstep((SHOW - age) / 0.4) : 0;
    }

    @Override
    boolean click(Spot spot, MouseButtonEvent event) {
        if (spot.option() < 0) return false;
        if (menu().clickMenuButton(mc.player, spot.option())) mc.gameMode.handleInventoryButtonClick(menu().containerId, spot.option());
        return true;
    }

    @Override
    List<Component> tooltip(Spot spot) {
        if (spot.option() < 0) return super.tooltip(spot);
        int i = spot.option(), price = i + 1;
        List<Component> lines = new ArrayList<>();
        var clue = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(menu().enchantClue[i]);
        lines.add(Component.translatable("container.enchant.clue", clue.isEmpty() ? "" : Enchantment.getFullname(clue.get(), menu().levelClue[i])).withStyle(ChatFormatting.WHITE));
        if (mc.player.hasInfiniteMaterials()) return lines;
        if (mc.player.experienceLevel < menu().costs[i]) {
            lines.add(Component.translatable("container.enchant.level.requirement", menu().costs[i]).withStyle(ChatFormatting.RED));
        } else {
            lines.add((price == 1 ? Component.translatable("container.enchant.lapis.one") : Component.translatable("container.enchant.lapis.many", price))
                    .withStyle(menu().getGoldCount() >= price ? ChatFormatting.GRAY : ChatFormatting.RED));
            lines.add((price == 1 ? Component.translatable("container.enchant.level.one") : Component.translatable("container.enchant.level.many", price)).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
