package gg.fotia.enchantment.pipeline.trigger.impl;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.pipeline.EffectPipeline;
import gg.fotia.enchantment.pipeline.trigger.Trigger;
import gg.fotia.enchantment.pipeline.trigger.TriggerContext;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.Event;
import org.bukkit.inventory.EquipmentSlot;

/**
 * 交互方块触发器 - 玩家右键点击方块时触发
 */
public class InteractBlockTrigger implements Trigger, Listener {

    private EffectPipeline pipeline;

    @Override
    public String getId() {
        return "INTERACT_BLOCK";
    }

    @Override
    public void register(EffectPipeline pipeline) {
        this.pipeline = pipeline;
        FotiaEnchantment.getInstance().getServer().getPluginManager()
                .registerEvents(this, FotiaEnchantment.getInstance());
    }

    @Override
    public void unregister() {
        HandlerList.unregisterAll(this);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        boolean air = event.getAction() == Action.RIGHT_CLICK_AIR;
        if (air) {
            // 空气交互默认禁止使用方块，不能按 isCancelled() 过滤。
            if (event.getHand() != EquipmentSlot.HAND || event.useItemInHand() == Event.Result.DENY
                    || event.getItem() == null) return;
        } else if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.isCancelled()) {
            return;
        }
        Player player = event.getPlayer();
        TriggerContext context = TriggerContext.builder()
                .player(player)
                .event(event)
                .item(event.getItem())
                .value(1)
                .altValue(0)
                .variant(air ? "AIR" : "BLOCK")
                .triggerId(getId())
                .build();
        if (air) pipeline.executeForItem(context, event.getItem());
        else pipeline.execute(context);
    }
}
