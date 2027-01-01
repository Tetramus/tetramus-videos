package pl.tetramus.bettergraphics.client.hands;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pl.tetramus.bettergraphics.client.CinematicController;
import pl.tetramus.bettergraphics.client.ui.FlatButton;
import pl.tetramus.bettergraphics.core.Lens;
import pl.tetramus.bettergraphics.core.Maths;

/**
 * Stands in for an ordinary menu: the slots lie on a block in the world and in the backpack instead of on a grey panel.
 * It uses the same menu and sends the same clicks as the ordinary screen, so servers notice no difference.
 */
public final class HandScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private static final double HAMMER = 0.9;
    private static final int AWAY = -10000;
    private final Screen ordinary;
    private final @Nullable Scene scene;
    private final Backpack pack;
    private final Map<Slot, ItemStack> seen = new HashMap<>();
    private final Map<Slot, Double> since = new HashMap<>();
    private final double opened = Util.getNanos() / 1e9;
    private Lens lens = new Lens(0, 0, 70, 16, 9);
    private Vec3 eye = Vec3.ZERO;
    private double mouseX, mouseY, last = opened, pressed = -10;
    private @Nullable Vec3 hand;
    private @Nullable Spot hover;
    private boolean swallow, leaving;

    HandScreen(T menu, Inventory inventory, Component title, Screen ordinary, @Nullable Scene scene) {
        super(menu, inventory, title);
        this.ordinary = ordinary;
        this.scene = scene;
        pack = new Backpack(menu, inventory, scene != null);
        if (scene != null) scene.screen = this;
    }

    public boolean onBlock() { return scene != null; }

    @Nullable Scene scene() { return scene; }

    @Override
    protected void init() {
        super.init();
        // Nothing of the grey panel is drawn, and its place is far away from the cursor.
        leftPos = topPos = AWAY;
        Component text = Scene.text("ordinary");
        int w = font.width(text) + 14;
        addRenderableWidget(new FlatButton(6, height - 22, w, 16, text, false, () -> {
            leaving = true;
            Hands.openOrdinary(ordinary);
        }));
        if (scene != null) scene.init();
    }

    void typeInto(EditBox box) {
        addWidget(box);
        setFocused(box);
    }

    // --- Drawing in the world

    void draw(Brush b) {
        lens = b.lens;
        eye = b.eye;
        double seconds = Math.min(0.1, b.time - last);
        last = b.time;
        for (Slot slot : menu.slots) {
            ItemStack stack = slot.getItem(), old = seen.get(slot);
            if (old == null || !ItemStack.isSameItem(old, stack)) {
                if (old != null) since.put(slot, b.time);
                seen.put(slot, stack.copy());
            }
        }
        pack.aim(lens, mouseX, mouseY, Maths.clamp01((b.time - opened) / 0.45), b.time, seconds, scene == null && CinematicController.open());
        hover = spotAt(mouseX, mouseY);
        if (scene != null) {
            scene.draw(b, hover);
            hands(b, seconds);
        }
        pack.draw(b.near(net.minecraft.util.LightCoordsUtil.max(b.light, net.minecraft.util.LightCoordsUtil.pack(13, 0))), title, hover, this);
    }

    /** Point in the world the working hand should touch, or null to rest. */
    private @Nullable Vec3 reach(Brush b) {
        if (hover != null && hover.slot() != null && !fromScene(hover) || pack.over(lens, mouseX, mouseY)) return null;
        if (hover != null) return hover.at();
        Vec3 ray = Brush.vec(lens.ray(mouseX, mouseY)), focus = scene.focus();
        double top = scene.surface() + scene.pos.getY();
        if (!Double.isNaN(top) && ray.y < -0.05) {
            Vec3 p = eye.add(ray.scale((top - eye.y) / ray.y));
            if (p.subtract(focus).horizontalDistance() < 0.75) return p;
        }
        Vec3 free = eye.add(ray.scale(focus.subtract(eye).dot(b.camBack.scale(-1))));
        // An empty hand only comes along near the block.
        return menu.getCarried().isEmpty() && free.distanceTo(focus) > 0.62 ? null : free;
    }

    private boolean fromScene(Spot spot) {
        for (Spot s : scene.spots()) if (s.same(spot)) return true;
        return false;
    }

    private void hands(Brush b, double seconds) {
        Vec3 focus = scene.focus(), d = focus.subtract(eye);
        double x = d.dot(b.camRight) / d.dot(b.camBack.scale(-1)), h = lens.halfHeight;
        boolean lefty = minecraft.player.getMainArm() == HumanoidArm.LEFT;
        double sign = lefty ? -1 : 1, depth = 0.72;
        double breath = 0.008 * Math.sin(b.time * 1.6), embrace = scene.embrace(), strike = scene.strike();
        Vec3 restWork = b.camera((x + sign * 0.62 * h) * depth, (-0.80 * h + breath) * depth, depth), restOther = b.camera((x - sign * 0.62 * h) * depth, (-0.80 * h - breath) * depth, depth);
        Vec3 shoulderWork = b.camera(x * 0.5 + sign * 0.78, -0.7, 0.12), shoulderOther = b.camera(x * 0.5 - sign * 0.36, -0.62, 0.12);
        Vec3 touch = reach(b);
        ItemStack carried = menu.getCarried();
        // The fist stays a little nearer than the item, so it does not cover it.
        Vec3 target = touch == null ? restWork : touch.add(shoulderWork.subtract(touch).normalize().scale(carried.isEmpty() ? 0.07 : 0.12));
        double push = Math.exp(-Math.pow((b.time - pressed - 0.07) / 0.05, 2));
        if (touch != null) target = target.add(touch.subtract(eye).normalize().scale(0.05 * push));
        if (strike < 0 && embrace > 0) target = target.lerp(focus.add(b.camRight.scale(sign * 0.2)).subtract(0, 0.05, 0), embrace);
        hand = hand == null || hand.distanceTo(target) > 3 ? restWork : hand.lerp(target, Maths.approach(20, seconds));
        Vec3 other = restOther.lerp(focus.subtract(b.camRight.scale(sign * 0.2)).subtract(0, 0.05, 0), embrace);
        if (strike >= 0) {
            hammer(b, strike, sign, shoulderWork, lefty, focus);
        } else {
            Arms.draw(b, lefty, hand, shoulderWork);
            Vec3[] tool = scene.tool(b.time);
            if (tool != null) Hammer.draw(b, tool[0], tool[1], tool[2], HAMMER);
            if (!carried.isEmpty() && touch != null) {
                Vec3 at = hand.add(b.camUp.scale(0.07)).subtract(shoulderWork.subtract(hand).normalize().scale(0.09)).add(b.camBack.scale(0.03));
                double turn = 0.25 * Math.sin(b.time * 1.7);
                b.item(carried, at, b.camRight.scale(Math.cos(turn)).add(b.camBack.scale(Math.sin(turn))), b.camUp, Brush.block(carried) ? 0.13 : 0.19);
            }
        }
        Arms.draw(b, !lefty, other, shoulderOther);
    }

    /** Takes the floating hammer, swings it once: up, down at 60 %, and lets it float again. */
    private void hammer(Brush b, double t, double sign, Vec3 shoulder, boolean lefty, Vec3 focus) {
        double lift = t < 0.35 ? Maths.smoothstep(t / 0.35) : t < 0.6 ? 1 - Math.pow((t - 0.35) / 0.25, 2) : 0.25 * Maths.smoothstep((t - 0.6) / 0.4);
        Vec3 fist = focus.add(b.camRight.scale(sign * 0.3)).add(b.camUp.scale(-0.05 + lift * 0.17)).add(b.camBack.scale(0.12));
        double a = Math.toRadians(sign * (75 - lift * 85));
        Vec3 along = b.camUp.scale(Math.cos(a)).subtract(b.camRight.scale(Math.sin(a)));
        // A slight turn shows more than one side of the head.
        Vec3 hit = b.camRight.scale(-sign * Math.cos(a)).subtract(b.camUp.scale(sign * Math.sin(a)));
        hit = hit.scale(0.9).add(b.camBack.scale(0.44)).normalize();
        Vec3[] tool = scene.tool(b.time);
        if (tool != null) {
            double held = Maths.smoothstep(t / 0.25) * Maths.smoothstep((1 - t) / 0.25);
            fist = tool[0].lerp(fist, held);
            along = tool[1].lerp(along, held).normalize();
            hit = tool[2].lerp(hit, held);
            hit = hit.subtract(along.scale(hit.dot(along))).normalize();
        }
        hand = fist;
        Arms.draw(b, lefty, fist, shoulder);
        Hammer.draw(b, fist, along, hit, HAMMER);
    }

    // --- State the drawing asks for

    /** Item to show in a slot, including what a drag is about to leave there. */
    ItemStack shown(Slot slot) {
        ItemStack carried = menu.getCarried();
        if (isQuickCrafting && quickCraftSlots.size() > 1 && quickCraftSlots.contains(slot) && slot.getItem().isEmpty()) return carried.copyWithCount(1);
        return slot.getItem();
    }

    boolean spreading(Slot slot) { return isQuickCrafting && quickCraftSlots.size() > 1 && quickCraftSlots.contains(slot); }

    /** 1 right after an item arrived in the slot, falling to 0. */
    double fresh(Slot slot) {
        double age = last - since.getOrDefault(slot, -10.0);
        return age < 0.22 ? Math.pow(1 - age / 0.22, 2) : 0;
    }

    private @Nullable Spot spotAt(double x, double y) {
        for (Spot s : pack.spots()) if (s.hit(lens, Vec3.ZERO, x, y)) return s;
        if (scene == null || pack.over(lens, x, y)) return null;
        for (Spot s : scene.spots()) if (s.hit(lens, eye, x, y)) return s;
        return null;
    }

    // --- Ordinary menu behaviour, with places instead of panel coordinates

    @Override
    protected boolean isHovering(int left, int top, int w, int h, double x, double y) {
        Spot s = spotAt(x, y);
        return s != null && s.slot() != null && s.slot().x == left && s.slot().y == top;
    }

    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top) { return scene == null && !pack.over(lens, x, y); }

    void click(Slot slot, ContainerInput input) { slotClicked(slot, slot.index, 0, input); }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        pressed = Util.getNanos() / 1e9;
        Spot spot = spotAt(event.x(), event.y());
        swallow = scene != null && spot != null && scene.click(spot, event);
        boolean result = swallow || super.mouseClicked(event, doubleClick);
        if (scene instanceof AnvilScene) scene.tick();
        return result;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (swallow) {
            swallow = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!event.isEscape() && scene != null && scene.key(event)) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) { return scene != null && scene.type(event) || super.charTyped(event); }

    @Override
    protected void containerTick() {
        if (scene != null) scene.tick();
    }

    @Override
    public void removed() {
        if (!leaving) super.removed();
    }

    // --- The flat part of the picture

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int x, int y, float a) {
        mouseX = x;
        mouseY = y;
        int[] m = pack.mirror(lens);
        if (m != null && m[2] > m[0] + 4 && last - opened > 0.4) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, m[0], m[1], m[2], m[3], (int) ((m[3] - m[1]) * 0.42), 0.0625f, x, y, minecraft.player);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int x, int y) {}

    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int x, int y) {}

    @Override
    public void extractCarriedItem(GuiGraphicsExtractor g, int x, int y) {
        if (scene == null || pack.over(lens, x, y)) super.extractCarriedItem(g, x, y);
        else if (menu.getCarried().getCount() > 1) g.text(font, "×" + menu.getCarried().getCount(), x + 9, y + 7, -1);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int x, int y) {
        super.extractTooltip(g, x, y);
        if (scene == null || hover == null || !menu.getCarried().isEmpty() || hover.slot() != null && (hover.slot().hasItem() || !fromScene(hover))) return;
        List<Component> lines = scene.tooltip(hover);
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, x, y);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (scene instanceof FurnaceScene && hover != null && fromScene(hover)) {
            lines = new java.util.ArrayList<>(lines);
            for (Component c : scene.tooltip(hover)) lines.add(c.copy().withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        return lines;
    }
}
