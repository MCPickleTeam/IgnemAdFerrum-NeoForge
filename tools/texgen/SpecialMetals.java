import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

public class SpecialMetals extends Helmets {
 static final List<String> SPECIAL = List.of("black_steel", "hartstal", "moralite", "cursed_moralite");
 static final List<String> ITEMS = List.of("bloom", "nugget", "rod", "wire", "chains", "mail_sheet", "helmet_bowl", "breastplate", "backplate", "vambrace_tube", "greave_shell",
  "gauntlet_plates", "mail_coif", "mail_hauberk", "mail_chausses", "helmet", "helmet_chained", "helmet_lined", "gauntlets", "gauntlets_chained", "gauntlets_lined");
 static final List<String> STOCK = List.of("ingot", "plate", "armor_plate", "nails");
 static final List<String> WORN = List.of("mail_coif", "mail_hauberk", "mail_chausses", "helmet", "helmet_chained", "helmet_lined", "helmet_extra", "gauntlets", "gauntlets_lined", "gauntlets_extra");

 static int light(int c) { return ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) / 10; }
 static boolean metal(int c) { int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)); return (c >>> 24) > 0 && (max - min < 26 || max < 50); }
 static BufferedImage recolour(BufferedImage from, int[] ramp) {
  int low = 255, high = 0;
  for (int y = 0; y < from.getHeight(); y++) for (int x = 0; x < from.getWidth(); x++) if (metal(from.getRGB(x, y))) { int l = light(from.getRGB(x, y)); low = Math.min(low, l); high = Math.max(high, l); }
  BufferedImage to = new BufferedImage(from.getWidth(), from.getHeight(), BufferedImage.TYPE_INT_ARGB);
  for (int y = 0; y < from.getHeight(); y++) for (int x = 0; x < from.getWidth(); x++) {
   int c = from.getRGB(x, y);
   to.setRGB(x, y, metal(c) ? c & 0xff000000 | tone(ramp, 5.6 * (light(c) - low) / Math.max(1, high - low)) & 0xffffff : c);
  }
  return to;
 }

 public static void main(String[] args) throws Exception {
  Path assets = Path.of("src/main/resources/assets/epos"), items = assets.resolve("textures/item"), worn = assets.resolve("textures/entity/worn");
  for (String id : SPECIAL) {
   int[] ramp = RAMPS[List.of(METALS).indexOf(id)];
   for (String item : ITEMS) if (!item.equals("bloom") || !id.equals("hartstal")) save(recolour(ImageIO.read(items.resolve("steel_" + item + ".png").toFile()), ramp), items.resolve(id + "_" + item + ".png"));
   for (String item : STOCK) if (!id.equals("black_steel") || item.equals("nails")) save(recolour(ImageIO.read(items.resolve("steel_" + item + ".png").toFile()), ramp), items.resolve(id + "_" + item + ".png"));
   for (String piece : WORN) save(recolour(ImageIO.read(worn.resolve("steel_" + piece + ".png").toFile()), ramp), worn.resolve(id + "_" + piece + ".png"));
   for (Path dir : List.of(worn, assets.resolve("items"), assets.resolve("models/item"), assets.resolve("worn_extras"))) try (var files = Files.list(dir)) {
    for (Path file : files.toList()) {
     String name = file.getFileName().toString();
     if (!name.matches("steel_(helmet|gauntlets|mail_(coif|hauberk|chausses))[a-z_]*\\.(png|json)") || name.contains("bowl") || name.contains("plates")) continue;
     Path to = dir.resolve(id + name.substring(5));
     if (name.endsWith(".json")) Files.writeString(to, Files.readString(file).replace("epos:item/steel_", "epos:item/" + id + "_"));
     else if (!Files.exists(to)) Files.copy(file, to);
    }
   }
  }
  System.out.println("special metals: " + SPECIAL.size());
 }
}
