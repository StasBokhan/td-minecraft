package td.play;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import td.core.Game;
import td.map.Realm;
import td.ui.BazaarMenu;
import td.ui.MatchMenu;
import td.ui.Menu;
import td.ui.TroopsMenu;
import td.view.Arena;

/** Что делает игрок: клики, выстрелы, вход и выход. Всё лишнее (ломать, бросать, получать урон) отключено. */
public final class Events implements Listener {
    private final org.bukkit.plugin.Plugin plugin;
    private final Lobby lobby;

    public Events(org.bukkit.plugin.Plugin plugin, Lobby lobby) {
        this.plugin = plugin;
        this.lobby = lobby;
    }

    private Session session(Player p) {
        return lobby.match() == null ? null : lobby.match().of(p);
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        if (Boolean.getBoolean("td.test")) e.getPlayer().setOp(true);
        Bukkit.getScheduler().runTask(plugin, () -> lobby.welcome(e.getPlayer()));
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        lobby.quit(e.getPlayer());
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent e) {
        Session s = session(e.getPlayer());
        e.setRespawnLocation(s == null ? lobby.arena().rest() : lobby.arena().lookout(s.g.team));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void use(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.OFF_HAND) {
            e.setCancelled(true);
            return;
        }
        Player p = e.getPlayer();
        Material held = p.getInventory().getItemInMainHand().getType();
        boolean right = e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK, left = e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK;
        if (held != Material.BOW) e.setCancelled(true);
        else e.setUseInteractedBlock(Event.Result.DENY); // стрелять можно, а щёлкать люками на башнях нет
        if (!right && !left) return;
        if (right && e.getClickedBlock() != null && Tag.WOODEN_DOORS.isTagged(e.getClickedBlock().getType())) { // двери домов и башен открываются с чем угодно в руке
            e.setUseInteractedBlock(Event.Result.ALLOW);
            e.setUseItemInHand(Event.Result.DENY);
            return;
        }
        if (held == Material.BOOK) {
            lobby.guide(p, null);
            return;
        }
        Session s = session(p);
        if (s == null) {
            if (held == Material.COMPASS) lobby.menu(p);
            return;
        }
        switch (held) {
            case BLAZE_ROD, AIR -> {
                if (right) s.match.wand(s, p.isSneaking());
            }
            case CHEST -> {
                if (right) new TroopsMenu(s).open();
                else if (p.isSneaking()) s.match.auto(s);
                else s.match.again(s);
            }
            case STONE_BRICKS -> {
                if (right) new BazaarMenu(s).open();
            }
            case SPLASH_POTION -> {
                if (right) s.match.cast(s);
            }
            case WOODEN_SWORD, STONE_SWORD, IRON_SWORD -> {
                if (right) s.match.use(s, true);
            }
            case BOW -> {
                if (left) s.match.use(s, false);
            }
            case CLOCK -> {
                if (right) new MatchMenu(s).open();
            }
            default -> { }
        }
    }

    @EventHandler
    public void useEntity(PlayerInteractEntityEvent e) {
        e.setCancelled(true);
        Session s = session(e.getPlayer());
        if (s != null && e.getHand() == EquipmentSlot.HAND && sword(e.getPlayer())) s.match.use(s, true);
    }

    private static boolean sword(Player p) {
        return Tag.ITEMS_SWORDS.isTagged(p.getInventory().getItemInMainHand().getType());
    }

    /** Удар по кукле моба. Сам Minecraft урон не считает: всё решают правила. */
    @EventHandler
    public void attack(PrePlayerAttackEntityEvent e) {
        e.setCancelled(true);
        Session s = session(e.getPlayer());
        if (s == null) return;
        Game.Unit u = s.match.show.dolls.unit(e.getAttacked());
        if (u != null && sword(e.getPlayer())) s.match.slash(s, u);
        else if (e.getPlayer().getInventory().getItemInMainHand().getType() == Material.BOW) s.match.use(s, false);
    }

    @EventHandler
    public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || p.getGameMode() == org.bukkit.GameMode.CREATIVE) return;
        e.setCancelled(true);
        if (e.getView().getTopInventory().getHolder(false) instanceof Menu m && e.getClickedInventory() == e.getView().getTopInventory()) m.click(e.getSlot(), e.getClick());
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (e.getWhoClicked().getGameMode() != org.bukkit.GameMode.CREATIVE) e.setCancelled(true);
    }

    // ---------- лук ----------

    @EventHandler
    public void bow(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        if (e.getProjectile() instanceof AbstractArrow a) {
            a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            a.setPersistent(false);
            a.setLifetimeTicks(1100);
        }
    }

    @EventHandler
    public void hit(ProjectileHitEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        e.setCancelled(e.getHitEntity() != null);
        if (e.getHitEntity() != null) {
            Session s = session(p);
            Game.Unit u = s == null ? null : s.match.show.dolls.unit(e.getHitEntity());
            if (u != null) s.match.hit(s, u, e.getEntity().getScoreboardTags().contains(Match.BURST));
        }
        e.getEntity().remove();
    }

    // ---------- запреты ----------

    private static void keep(Player p, Cancellable e) {
        if (p.getGameMode() != org.bukkit.GameMode.CREATIVE) e.setCancelled(true);
    }

    @EventHandler
    public void breakBlock(BlockBreakEvent e) {
        keep(e.getPlayer(), e);
    }

    @EventHandler
    public void place(BlockPlaceEvent e) {
        keep(e.getPlayer(), e);
    }

    @EventHandler
    public void drop(PlayerDropItemEvent e) {
        keep(e.getPlayer(), e);
    }

    /** Достижения и рецепты в игре не нужны, а их всплывающие окна мешают. */
    @EventHandler
    public void advancement(PlayerAdvancementCriterionGrantEvent e) {
        e.setCancelled(true);
    }

    @EventHandler
    public void recipe(PlayerRecipeDiscoverEvent e) {
        e.setCancelled(true);
    }

    /** Лук не изнашивается. */
    @EventHandler
    public void wear(PlayerItemDamageEvent e) {
        e.setCancelled(true);
    }

    @EventHandler
    public void swap(PlayerSwapHandItemsEvent e) {
        e.setCancelled(true);
    }

    @EventHandler
    public void pickup(EntityPickupItemEvent e) {
        e.setCancelled(true);
    }

    @EventHandler
    public void hunger(FoodLevelChangeEvent e) {
        e.setCancelled(true);
    }

    @EventHandler
    public void damage(EntityDamageEvent e) {
        e.setCancelled(true);
    }

    /** Солнце и лава мобов не поджигают: на настройку «не гореть днём» зомби в 26.3 не смотрят. */
    @EventHandler
    public void combust(EntityCombustEvent e) {
        if (lobby.at(e.getEntity().getWorld()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void change(EntityChangeBlockEvent e) {
        e.setCancelled(true);
    }

    /** Вода и лава не растекаются, когда рядом растёт башня. */
    @EventHandler
    public void flow(BlockFromToEvent e) {
        e.setCancelled(true);
    }

    /** Кораллы под куполами не сохнут, лёд и снег не тают. */
    @EventHandler
    public void fade(BlockFadeEvent e) {
        e.setCancelled(true);
    }

    @EventHandler
    public void sleep(PlayerBedEnterEvent e) {
        e.setCancelled(true);
    }

    /** Улетать далеко от карты незачем: там пусто. Кто упал вниз, возвращается. */
    @EventHandler(ignoreCancelled = true)
    public void move(PlayerMoveEvent e) {
        Location l = e.getTo();
        Arena a = lobby.at(l.getWorld());
        if (a == null || e.getPlayer().getGameMode() == org.bukkit.GameMode.CREATIVE) return;
        Realm m = a.map;
        double x = Math.max(-60, Math.min(m.axis * 2 + 60, l.getX())), z = Math.max(m.north, Math.min(m.south, l.getZ())), y = Math.min(m.ceiling, l.getY());
        if (l.getY() < m.floor) {
            Session s = session(e.getPlayer());
            e.getPlayer().teleport(s == null ? lobby.arena().rest() : lobby.arena().lookout(s.g.team));
        } else if (x != l.getX() || z != l.getZ() || y != l.getY()) e.setTo(new Location(l.getWorld(), x, y, z, l.getYaw(), l.getPitch()));
    }
}
