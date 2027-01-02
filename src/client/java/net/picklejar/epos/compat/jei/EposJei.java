package net.picklejar.epos.compat.jei;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.Epos;
import net.picklejar.epos.smithing.AnvilWork;
import net.picklejar.epos.smithing.BloomeryBlockEntity;
import net.picklejar.epos.smithing.Crucibles;
import net.picklejar.epos.smithing.Crushing;
import net.picklejar.epos.smithing.MailWork;
import net.picklejar.epos.smithing.Milling;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.SmithingSync;

@JeiPlugin
public final class EposJei implements IModPlugin {
    static final IRecipeType<Crushing.Crush> CRUSHING = type("crushing", Crushing.Crush.class);
    static final IRecipeType<BloomeryBlockEntity.Yield> BLOOMERY = type("bloomery", BloomeryBlockEntity.Yield.class);
    static final IRecipeType<AnvilWork.Work> ANVIL = type("anvil", AnvilWork.Work.class);
    static final IRecipeType<CrucibleCraft.Pour> CRUCIBLE = type("crucible", CrucibleCraft.Pour.class);
    static final IRecipeType<Crucibles.Cement> CEMENTATION = type("cementation", Crucibles.Cement.class);
    static final IRecipeType<Milling.Grind> MILLING = type("milling", Milling.Grind.class);
    static final IRecipeType<DryCraft.Dry> DRYING = type("drying", DryCraft.Dry.class);
    static final IRecipeType<MailWork.Job> BENCH = type("bench", MailWork.Job.class);
    static final IRecipeType<net.picklejar.epos.vat.VatRecipe> VAT = type("vat", net.picklejar.epos.vat.VatRecipe.class);
    static final IRecipeType<net.picklejar.epos.vat.BoilingRecipe> BOILING = type("boiling", net.picklejar.epos.vat.BoilingRecipe.class);
    static final IRecipeType<WorkCraft.Step> CHOPPING = type("chopping", WorkCraft.Step.class);
    static final IRecipeType<WorkCraft.Step> HEWING = type("hewing", WorkCraft.Step.class);
    static final IRecipeType<WorkCraft.Step> WEAVING = type("weaving", WorkCraft.Step.class);
    static final IRecipeType<WorkCraft.Step> SCRAPING = type("scraping", WorkCraft.Step.class);
    static final IRecipeType<WorkCraft.Step> QUICK = type("quick", WorkCraft.Step.class);
    static final IRecipeType<AssemblyCraft.Tool> ASSEMBLY = type("assembly", AssemblyCraft.Tool.class);

    private static final Map<IRecipeType<?>, Set<Object>> ADDED = new HashMap<>();
    private static IJeiRuntime runtime;
    private static ItemStack hammer = ItemStack.EMPTY;

    static {
        SmithingSync.listen(EposJei::refresh);
    }

    private static <T> IRecipeType<T> type(String name, Class<T> recipe) {
        return IRecipeType.create(Epos.MODID, name, recipe);
    }

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(Epos.MODID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new CrushCraft(gui), new BloomeryCraft(gui), new AnvilCraft(gui), new CrucibleCraft(gui),
                new CementCraft(gui), new MillCraft(gui), new VatCraft(gui), new BoilCraft(gui), new DryCraft(gui), new BenchCraft(gui), new AssemblyCraft(gui),
                new WorkCraft(gui, CHOPPING, "epos:oak_chopping_block"), new WorkCraft(gui, HEWING, "minecraft:stripped_oak_log"),
                new WorkCraft(gui, WEAVING, "epos:hand_loom"), new WorkCraft(gui, SCRAPING, "epos:hide_frame"),
                new WorkCraft(gui, QUICK, "minecraft:crafting_table"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(CHOPPING, net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                .filter(net.picklejar.epos.wood.ChoppingBlock.class::isInstance).map(ItemStack::new).toArray(ItemStack[]::new));
        station(registration, WEAVING, "hand_loom");
        station(registration, SCRAPING, "hide_frame");
        station(registration, QUICK, "assembly_bench");
        station(registration, BLOOMERY, "bloomery");
        station(registration, ANVIL, "smithing_anvil", "forge");
        station(registration, CRUCIBLE, "ceramic_crucible", "cast_iron_crucible", "ingot_mould", "forge");
        station(registration, CEMENTATION, "cementation_crucible", "forge");
        station(registration, MILLING, "millstone");
        station(registration, VAT, "vat");
        station(registration, BOILING, "copper_kettle", "bronze_kettle");
        station(registration, DRYING, "fiber_rack");
        station(registration, BENCH, "assembly_bench");
        station(registration, ASSEMBLY, "assembly_bench");
        station(registration, RecipeTypes.CRAFTING, "assembly_bench");
    }

    private static void station(IRecipeCatalystRegistration registration, IRecipeType<?> type, String... ids) {
        registration.addCraftingStation(type, Stream.of(ids).map(id -> Craft.stack("epos:" + id, 1)).toArray(ItemStack[]::new));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jei) {
        runtime = jei;
        ADDED.clear();
        refresh();
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    private static void refresh() {
        if (runtime == null) {
            return;
        }
        hammer = ItemStack.EMPTY;
        show(CRUSHING, Crushing.all());
        show(BLOOMERY, BloomeryBlockEntity.yields().stream().sorted(Comparator.comparing(BloomeryBlockEntity.Yield::input)).toList());
        show(ANVIL, AnvilWork.works().stream().sorted(Comparator.comparing(AnvilWork.Work::input)).toList());
        show(CRUCIBLE, Stream.concat(Crucibles.alloys().stream().map(CrucibleCraft.Pour::of),
                Crucibles.melts().stream().filter(melt -> !melt.input().equals(melt.result())).map(CrucibleCraft.Pour::of)).toList());
        show(CEMENTATION, Crucibles.cements());
        show(MILLING, Milling.all());
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null) {
            show(QUICK, WorkCraft.quick(level));
            show(VAT, net.picklejar.epos.vat.Vats.vatRecipes(level));
            show(BOILING, net.picklejar.epos.vat.Vats.boilingRecipes(level));
        }
        show(DRYING, List.of(new DryCraft.Dry("epos:plant_fiber", "epos:dried_fiber")));
        show(CHOPPING, WorkCraft.chopping());
        show(WEAVING, WorkCraft.frames("hand_loom"));
        show(SCRAPING, WorkCraft.frames("hide_frame"));
        show(HEWING, WorkCraft.hewing());
        show(BENCH, MailWork.jobs());
        show(ASSEMBLY, AssemblyCraft.tools());
    }

    @SuppressWarnings("unchecked")
    private static <T> void show(IRecipeType<T> type, List<T> recipes) {
        Set<T> added = (Set<T>) ADDED.computeIfAbsent(type, k -> new LinkedHashSet<>());
        var manager = runtime.getRecipeManager();
        manager.hideRecipes(type, added.stream().filter(recipe -> !recipes.contains(recipe)).toList());
        manager.unhideRecipes(type, recipes.stream().filter(added::contains).toList());
        List<T> fresh = recipes.stream().filter(added::add).toList();
        if (!fresh.isEmpty()) {
            manager.addRecipes(type, fresh);
        }
    }

    static ItemStack hammer() {
        if (hammer.isEmpty()) {
            for (ModularTools.Module head : ModularTools.heads("hammer")) {
                if (head.material().equals("iron")) {
                    hammer = ModularTools.install(ModularTools.asTool(Craft.stack(head.item(), 1)), "handle",
                            Craft.stack("minecraft:stick", 1), old -> { });
                }
            }
        }
        return hammer;
    }

    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGenericGuiContainerHandler(net.picklejar.epos.client.EposInventoryScreen.class, new mezz.jei.api.gui.handlers.IGuiContainerHandler<net.picklejar.epos.client.EposInventoryScreen<?>>() {
            @Override
            public java.util.List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(net.picklejar.epos.client.EposInventoryScreen<?> screen) {
                return screen.rightHand();
            }
        });
    }
}
