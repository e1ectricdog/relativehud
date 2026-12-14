package net.electricdog.relativehud.hud;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

// thanks fredo500

public class Pickups {
    private static final long MAX_AGE_NANOS = 10_000_000_000L;
    private static final Map<Item, Notice> NOTICES = new LinkedHashMap<>();
    private static Map<Item, Integer> previous;
    private static Player owner;

    public record Notice(ItemStack stack, int amount, long time) {
    }

    public static List<Notice> recent(float seconds) {
        long cutoff = System.nanoTime() - (long) (seconds * 1_000_000_000L);
        return NOTICES.values().stream().filter(notice -> notice.time() >= cutoff).toList();
    }

    public static void tick(Minecraft client) {
        Player player = client.player;

        if (player == null) {
            previous = null;
            owner = null;
            NOTICES.clear();
            return;
        }

        Map<Item, Integer> counts = new HashMap<>();
        Map<Item, ItemStack> samples = new HashMap<>();
        Inventory inventory = player.getInventory();

        for (int index = 0; index < inventory.getContainerSize(); index++) {
            count(inventory.getItem(index), counts, samples);
        }

        for (int index = 1; index <= 4; index++) {
            count(player.inventoryMenu.getSlot(index).getItem(), counts, samples);
        }

        count(player.containerMenu.getCarried(), counts, samples);
        long now = System.nanoTime();
        NOTICES.values().removeIf(notice -> now - notice.time() > MAX_AGE_NANOS);

        if (previous != null && owner == player && player.tickCount > 40 && player.containerMenu == player.inventoryMenu) {
            counts.forEach((item, amount) -> {
                int gained = amount - previous.getOrDefault(item, 0);

                if (gained > 0) {
                    Notice old = NOTICES.remove(item);
                    NOTICES.put(item, new Notice(samples.get(item), gained + (old == null ? 0 : old.amount()), now));
                }
            });
        }

        previous = counts;
        owner = player;
    }

    private static void count(ItemStack stack, Map<Item, Integer> counts, Map<Item, ItemStack> samples) {
        if (stack.isEmpty()) {
            return;
        }

        counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        samples.putIfAbsent(stack.getItem(), stack.copy());
    }
}