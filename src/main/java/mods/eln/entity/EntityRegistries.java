package mods.eln.entity;

import mods.eln.ElnMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Isolated Forge DeferredRegister declarations for the Entity module ({@link ReplicatorEntity}).
 */
public final class EntityRegistries {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ElnMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElnMod.MOD_ID);

    public static final RegistryObject<EntityType<ReplicatorEntity>> REPLICATOR =
            ENTITY_TYPES.register(
                    "replicator",
                    () -> EntityType.Builder.of(ReplicatorEntity::new, MobCategory.MONSTER)
                            .sized(0.6f, 0.7f)
                            .clientTrackingRange(8)
                            .build("replicator")
            );

    public static final RegistryObject<Item> REPLICATOR_SPAWN_EGG =
            ITEMS.register(
                    "replicator_spawn_egg",
                    () -> new ForgeSpawnEggItem(REPLICATOR, 0x2A2F33, 0xD85520, new Item.Properties())
            );

    private EntityRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
        ITEMS.register(modEventBus);
        modEventBus.addListener(EntityRegistries::onEntityAttributes);
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(REPLICATOR.get(), ReplicatorEntity.createAttributes().build());
    }
}
