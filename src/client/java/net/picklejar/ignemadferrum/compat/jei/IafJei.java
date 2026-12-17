package net.picklejar.ignemadferrum.compat.jei;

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
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.AnvilWork;
import net.picklejar.ignemadferrum.smithing.BloomeryBlockEntity;
import net.picklejar.ignemadferrum.smithing.Crucibles;
import net.picklejar.ignemadferrum.smithing.Crushing;
import net.picklejar.ignemadferrum.smithing.MailWork;
import net.picklejar.ignemadferrum.smithing.Milling;
import net.picklejar.ignemadferrum.smithing.ModularTools;
import net.picklejar.ignemadferrum.smithing.SmithingSync;

@JeiPlugin
public final class IafJei implements IModPlugin {
    static final IRecipeType<Crushing.Crush> CRUSHING = type("crushing", Crushing.Crush.class);
    static final IRecipeType<BloomeryBlockEntity.Yield> BLOOMERY = type("bloomery", BloomeryBlockEntity.Yield.class);
    static final IRecipeType<AnvilWork.Work> ANVIL = type("anvil", AnvilWork.Work.class);
    static final IRecipeType<CrucibleCraft.Pour> CRUCIBLE = type("crucible", CrucibleCraft.Pour.class);
    static final IRecipeType<Crucibles.Cement> CEMENTATION = type("cementation", Crucibles.Cement.class);
    static final IRecipeType<Milling.Grind> MILLING = type("milling", Milling.Grind.class);
    static final IRecipeType<DryCraft.Dry> DRYING = type("drying", DryCraft.Dry.class);
    static final IRecipeType<MailWork.Job> BENCH = type("bench", MailWork.Job.class);
    static final IRecipeType<AssemblyCraft.Tool> ASSEMBLY = type("assembly", AssemblyCraft.Tool.class);

    private static final Map<IRecipeType<?>, Set<Object>> ADDED = new HashMap<>();
    private static IJeiRuntime runtime;
    private static ItemStack hammer = ItemStack.EMPTY;

    static {
        SmithingSync.listen(IafJei::refresh);
    }

    private static <T> IRecipeType<T> type(String name, Class<T> recipe) {
        return IRecipeType.create(IgnemAdFerrum.MODID, name, recipe);
    }

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new CrushCraft(gui), new BloomeryCraft(gui), new AnvilCraft(gui), new CrucibleCraft(gui),
                new CementCraft(gui), new MillCraft(gui), new DryCraft(gui), new BenchCraft(gui), new AssemblyCraft(gui));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        station(registration, BLOOMERY, "bloomery");
        station(registration, ANVIL, "smithing_anvil", "forge");
        station(registration, CRUCIBLE, "ceramic_crucible", "cast_iron_crucible", "ingot_mould", "forge");
        station(registration, CEMENTATION, "cementation_crucible", "forge");
        station(registration, MILLING, "millstone");
        station(registration, DRYING, "fiber_rack");
        station(registration, BENCH, "assembly_bench");
        station(registration, ASSEMBLY, "assembly_bench");
        station(registration, RecipeTypes.CRAFTING, "assembly_bench");
    }

    private static void station(IRecipeCatalystRegistration registration, IRecipeType<?> type, String... ids) {
        registration.addCraftingStation(type, Stream.of(ids).map(id -> Craft.stack("iaf:" + id, 1)).toArray(ItemStack[]::new));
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

    // the smithing data can come before JEI is up or after it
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
        show(DRYING, List.of(new DryCraft.Dry("iaf:plant_fiber", "iaf:dried_fiber")));
        show(BENCH, MailWork.jobs());
        show(ASSEMBLY, AssemblyCraft.tools());
    }

    // JEI tells recipes apart by value: what was there before only gets hidden or shown again, never added twice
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
                            Craft.stack("iaf:tool_handle", 1), old -> { });
                }
            }
        }
        return hammer;
    }
}
