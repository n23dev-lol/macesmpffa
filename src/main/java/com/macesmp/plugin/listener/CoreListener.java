package com.macesmp.plugin.listener;

import com.macesmp.plugin.ArmorUtil;
import com.macesmp.plugin.FxHelper;
import com.macesmp.plugin.MaceSMPPlugin;
import com.macesmp.plugin.PlayerData;
import com.macesmp.plugin.Txt;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Join/quit/death handling and the Mace carry rules (inventory only, drops, pickup). */
public class CoreListener implements Listener {
    private final MaceSMPPlugin plugin;

    public CoreListener(MaceSMPPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean sb(ItemStack s) {
        return plugin.items().isSoulbound(s);
    }

    // ---------------- join / quit / respawn ----------------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.ensureData(p);
        plugin.later(() -> {
            if (!p.isOnline()) return;
            plugin.syncMace(p); // purges restored / duplicated / revoked maces
            ArmorUtil.enforce(plugin, p);
            plugin.spear().sync(p);
            plugin.sendPack(p);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        plugin.abilities().onQuit(p);
        plugin.data().save();
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        plugin.later(() -> {
            if (!p.isOnline()) return;
            plugin.syncMace(p);
            ArmorUtil.enforce(plugin, p);
        });
    }

    // ---------------- death: Maces vanish ----------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        plugin.abilities().endUltimate(victim, false);

        // the Mace never drops and is never kept: it vanishes, the kit gives a new one
        List<ItemStack> drops = e.getDrops();
        for (int i = drops.size() - 1; i >= 0; i--) {
            ItemStack s = drops.get(i);
            if (sb(s)) drops.remove(i);
            else drops.set(i, ArmorUtil.revertIfMarked(plugin, s));
        }
        List<ItemStack> keep = e.getItemsToKeep();
        for (int i = keep.size() - 1; i >= 0; i--) {
            if (sb(keep.get(i))) keep.remove(i);
        }
        plugin.items().removeAll(victim);
        plugin.later(() -> plugin.syncMace(victim));
    }

    // ---------------- Maces cannot be dropped ----------------

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent e) {
        if (!sb(e.getItemDrop().getItemStack())) return;
        e.setCancelled(true);
        plugin.abilities().actionBar(e.getPlayer(), "&cYou cannot drop your Mace.");
    }

    /** Safety net: a Mace can never exist as a dropped item. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onItemSpawn(org.bukkit.event.entity.ItemSpawnEvent e) {
        if (sb(e.getEntity().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPickupCheck(EntityPickupItemEvent e) {
        if (!sb(e.getItem().getItemStack())) return;
        e.setCancelled(true);
        e.getItem().remove();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent e) {
        if (sb(e.getItem().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHopperMove(InventoryMoveItemEvent e) {
        if (sb(e.getItem())) e.setCancelled(true);
    }

    /** Leftover Mace items from older worlds are removed when their chunk loads. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (org.bukkit.entity.Entity en : e.getEntities()) {
            if (en instanceof Item it && sb(it.getItemStack())) it.remove();
        }
    }

    // ---------------- storage lock ----------------

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityInteract(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof ItemFrame) && !(e.getRightClicked() instanceof ArmorStand)) return;
        Player p = e.getPlayer();
        ItemStack hand = e.getHand() == org.bukkit.inventory.EquipmentSlot.HAND
                ? p.getInventory().getItemInMainHand() : p.getInventory().getItemInOffHand();
        if (sb(hand)) e.setCancelled(true);
    }

    /** Any slot of the top inventory (chests, ender chest, hoppers, workstations, horses, ...). */
    private boolean isForeignSlot(InventoryView view, int raw, Player p) {
        return raw >= 0 && raw < view.getTopInventory().getSize();
    }

    private boolean shiftWouldStore(InventoryView view, Player p) {
        return view.getTopInventory().getType() != InventoryType.CRAFTING;
    }

    private boolean isBundle(ItemStack s) {
        return s != null && s.getType() != Material.AIR && s.getType().name().endsWith("BUNDLE");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent e) {
        HumanEntity who = e.getWhoClicked();
        if (!(who instanceof Player p)) return;
        InventoryView view = e.getView();
        int raw = e.getRawSlot();
        ItemStack cursor = e.getCursor();
        ItemStack current = e.getCurrentItem();
        ClickType click = e.getClick();
        boolean foreign = isForeignSlot(view, raw, p);
        boolean cancel = false;

        if (foreign && sb(cursor)) cancel = true;
        if (foreign && click == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0
                && sb(p.getInventory().getItem(e.getHotbarButton()))) cancel = true;
        if (foreign && click == ClickType.SWAP_OFFHAND && sb(p.getInventory().getItemInOffHand())) cancel = true;
        if (e.isShiftClick() && raw >= view.getTopInventory().getSize() && sb(current) && shiftWouldStore(view, p)) cancel = true;
        // bundles: neither direction
        if (sb(cursor) && isBundle(current)) cancel = true;
        if (isBundle(cursor) && sb(current)) cancel = true;
        if (click == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0 && isBundle(current)
                && sb(p.getInventory().getItem(e.getHotbarButton()))) cancel = true;

        if (cancel) {
            e.setCancelled(true);
            plugin.abilities().actionBar(p, "&cA Mace must stay in your own inventory.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent e) {
        if (!sb(e.getOldCursor())) return;
        if (!(e.getWhoClicked() instanceof Player dp)) return;
        for (int raw : e.getRawSlots()) {
            if (isForeignSlot(e.getView(), raw, dp)) {
                e.setCancelled(true);
                return;
            }
        }
    }
}
