package pers.solid.mishang.uc;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Unofficial, partial NeoForge 1.21.1 adaptation of Mishang Urban Construction.
 * Original mod and assets: SolidBlock (SolidBlock-cn/mishanguc), LGPL-3.0.
 *
 * MVP scope: the plain asphalt Road Block, with upstream registry id,
 * model, texture, crafting recipe and loot table. Other upstream families are
 * not registered yet and this class does not pretend to be complete parity.
 */
@Mod(MishangucNeoForge.MODID)
public final class MishangucNeoForge {
    public static final String MODID = "mishanguc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    /** Plain asphalt. Upstream properties: MapColor.GRAY, strength 0.5F. */
    public static final DeferredBlock<Block> ROAD_BLOCK = BLOCKS.register("road_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(0.5F)
                    .sound(SoundType.STONE)));
    public static final DeferredItem<BlockItem> ROAD_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("road_block", ROAD_BLOCK);

    /** Filled road paint variants: same plain full-cube runtime shape as upstream RoadBlock with LineColor NONE/base texture. */
    public static final DeferredBlock<Block> ROAD_FILLED_WITH_WHITE = BLOCKS.register("road_filled_with_white",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.5F).sound(SoundType.STONE)));
    public static final DeferredItem<BlockItem> ROAD_FILLED_WITH_WHITE_ITEM = ITEMS.registerSimpleBlockItem("road_filled_with_white", ROAD_FILLED_WITH_WHITE);
    public static final DeferredBlock<Block> ROAD_FILLED_WITH_YELLOW = BLOCKS.register("road_filled_with_yellow",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5F).sound(SoundType.STONE)));
    public static final DeferredItem<BlockItem> ROAD_FILLED_WITH_YELLOW_ITEM = ITEMS.registerSimpleBlockItem("road_filled_with_yellow", ROAD_FILLED_WITH_YELLOW);

    public MishangucNeoForge(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(this::addCreative);
        LOGGER.info("Mishang Urban Construction NeoForge MVP initialized: registered road_block only (partial adaptation)");
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(ROAD_BLOCK_ITEM);
            event.accept(ROAD_FILLED_WITH_WHITE_ITEM);
            event.accept(ROAD_FILLED_WITH_YELLOW_ITEM);
        }
    }
}
