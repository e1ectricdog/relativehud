package net.electricdog.relativehud.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.electricdog.relativehud.RelativeHudClient;
import net.electricdog.relativehud.slide.Control;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

public class GearWidget extends Widget {
    private static final int CELL = 18;
    private static final EquipmentSlot[] EQUIPMENT = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    private static final String[] NAMES = {"Helmet", "Chestplate", "Leggings", "Boots", "Main Hand", "Off Hand", "Arrows"};

    public boolean horizontal;
    private final boolean[] shown = {true, true, true, true, true, true, true};

    private record Gear(ItemStack stack, String count) {
    }

    @Override
    public WidgetType type() {
        return WidgetType.GEAR;
    }

    @Override
    protected int width() {
        int count = items().size();
        if (count == 0 && !RelativeHudClient.HUD.preview) {
            return 0;
        }

        return Math.round(((horizontal ? Math.max(1, count) : 1) * CELL + PADDING * 2) * scale);
    }

    @Override
    protected int height() {
        return Math.round(((horizontal ? 1 : Math.max(1, items().size())) * CELL + PADDING * 2) * scale);
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Rect bounds) {
        Minecraft client = Minecraft.getInstance();
        List<Gear> items = items();
        bounds.fill(graphics, background());
        graphics.pose().pushMatrix();
        graphics.pose().translate(bounds.x(), bounds.y());
        graphics.pose().scale(scale, scale);

        for (int index = 0; index < items.size(); index++) {
            Gear item = items.get(index);
            int left = PADDING + 1 + (horizontal ? index * CELL : 0);
            int top = PADDING + 1 + (horizontal ? 0 : index * CELL);

            if (item.stack().isEmpty()) {
                new Rect(left, top, 16, 16).outline(graphics, 0x40FFFFFF);
                continue;
            }

            graphics.item(item.stack(), left, top);

            if (item.count() == null) {
                graphics.itemDecorations(client.font, item.stack(), left, top);
            } else {
                graphics.itemDecorations(client.font, item.stack(), left, top, item.count());
            }
        }

        graphics.pose().popMatrix();
    }

    private List<Gear> items() {
        Player player = Minecraft.getInstance().player;
        List<Gear> items = new ArrayList<>();

        if (player == null) {
            return items;
        }

        for (int index = 0; index < EQUIPMENT.length; index++) {
            if (shown[index]) {
                items.add(new Gear(player.getItemBySlot(EQUIPMENT[index]), null));
            }
        }

        if (shown[EQUIPMENT.length]) {
            items.add(arrows(player));
        }

        if (!RelativeHudClient.HUD.preview) {
            items.removeIf(item -> item.stack().isEmpty());
        }

        return items;
    }

    private Gear arrows(Player player) {
        ItemStack weapon = weapon(player);
        ItemStack ammo = weapon.isEmpty() ? ItemStack.EMPTY : player.getProjectile(weapon);

        if (ammo.isEmpty()) {
            ammo = new ItemStack(Items.ARROW);
        }

        Inventory inventory = player.getInventory();
        int count = 0;

        for (int index = 0; index < inventory.getContainerSize(); index++) {
            if (ItemStack.isSameItemSameComponents(inventory.getItem(index), ammo)) {
                count += inventory.getItem(index).getCount();
            }
        }

        if (count == 0 && weapon.isEmpty()) {
            return new Gear(ItemStack.EMPTY, null);
        }

        return new Gear(ammo, String.valueOf(count));
    }

    private ItemStack weapon(Player player) {
        List<ItemStack> held = new ArrayList<>();
        held.add(player.getMainHandItem());
        held.add(player.getOffhandItem());

        for (int index = 0; index < 9; index++) {
            held.add(player.getInventory().getItem(index));
        }

        return held.stream().filter(stack -> stack.getItem() instanceof ProjectileWeaponItem).findFirst().orElse(ItemStack.EMPTY);
    }

    @Override
    public void addControls(List<Control> list) {
        for (int index = 0; index < NAMES.length; index++) {
            int slot = index;
            list.add(new Control.Check(NAMES[slot], () -> shown[slot], () -> shown[slot] = !shown[slot]));
        }
    }

    @Override
    public JsonObject save() {
        JsonObject data = super.save();
        data.addProperty("horizontal", horizontal);
        JsonArray list = new JsonArray();

        for (boolean visible : shown) {
            list.add(visible);
        }

        data.add("shown", list);
        return data;
    }

    @Override
    public void load(JsonObject data) {
        super.load(data);
        horizontal = data.get("horizontal").getAsBoolean();
        JsonArray list = data.getAsJsonArray("shown");

        for (int index = 0; index < shown.length; index++) {
            shown[index] = list.get(index).getAsBoolean();
        }
    }
}
