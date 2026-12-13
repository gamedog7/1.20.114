import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RedstoneTemplates {

    public static class BlockPlacement {
        public final int dx;
        public final int dy;
        public final int dz;
        public final String blockSpec;
        public final boolean secondPass;
        public final String containerItem;
        public final int containerCount;
        public final int containerSlots;

        public BlockPlacement(int dx, int dy, int dz, String blockSpec, boolean secondPass,
                              String containerItem, int containerCount, int containerSlots) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.blockSpec = blockSpec;
            this.secondPass = secondPass;
            this.containerItem = containerItem;
            this.containerCount = containerCount;
            this.containerSlots = containerSlots;
        }
    }

    public static class TemplateDef {
        public final String id;
        public final String cnName;
        public final String enName;
        public final String category;
        public final String usageHint;
        public final int colorRgb;
        public final int width;
        public final int height;
        public final int length;
        public final List<BlockPlacement> blocks = new ArrayList<>();

        public TemplateDef(String id, String cnName, String enName, String category, String usageHint,
                           int colorRgb, int width, int height, int length) {
            this.id = id;
            this.cnName = cnName;
            this.enName = enName;
            this.category = category;
            this.usageHint = usageHint;
            this.colorRgb = colorRgb;
            this.width = width;
            this.height = height;
            this.length = length;
        }
    }

    private static final Map<String, TemplateDef> TEMPLATES = new LinkedHashMap<>();

    static {
        buildAll();
    }

    public static Map<String, TemplateDef> getAll() {
        return TEMPLATES;
    }

    public static TemplateDef get(String id) {
        return TEMPLATES.get(id);
    }

    private static boolean isSecondPass(String spec) {
        String base = spec;
        int idx = spec.indexOf('[');
        if (idx >= 0) base = spec.substring(0, idx);
        return switch (base) {
            case "redstone_wire", "repeater", "comparator", "redstone_torch", "redstone_wall_torch",
                 "stone_button", "oak_button", "lever", "stone_pressure_plate", "oak_pressure_plate",
                 "sugar_cane", "tnt", "iron_door", "oak_door", "ladder", "rail", "powered_rail",
                 "oak_trapdoor", "iron_trapdoor", "tripwire_hook", "tripwire", "note_block" -> true;
            default -> false;
        };
    }

    private static void addBlock(TemplateDef t, int lx, int ly, int lz, String spec) {
        addBlock(t, lx, ly, lz, spec, null, 0, 0);
    }

    private static void addBlock(TemplateDef t, int lx, int ly, int lz, String spec,
                                 String item, int count, int slots) {
        if ("air".equals(spec)) return;
        t.blocks.add(new BlockPlacement(lx, ly, lz, spec, isSecondPass(spec), item, count, slots));
    }

    /**
     * Parses a layered grid definition:
     * layers[y][z] is a string of length width (x = 0..width-1).
     * Canonical orientation: z=0 is near player, z increases forward (NORTH = -Z in world).
     */
    private static TemplateDef fromLayers(String id, String cnName, String enName, String category,
                                          String usageHint, int colorRgb, String[][] layers,
                                          Map<Character, String> palette,
                                          Map<Character, String[]> containerMap) {
        int h = layers.length;
        int l = layers[0].length;
        int w = layers[0][0].length();
        TemplateDef t = new TemplateDef(id, cnName, enName, category, usageHint, colorRgb, w, h, l);
        for (int y = 0; y < h; y++) {
            if (layers[y].length != l) {
                throw new IllegalStateException("Template " + id + " layer " + y + " length mismatch");
            }
            for (int z = 0; z < l; z++) {
                String row = layers[y][z];
                if (row.length() != w) {
                    throw new IllegalStateException("Template " + id + " row " + y + "," + z + " width mismatch");
                }
                for (int x = 0; x < w; x++) {
                    char ch = row.charAt(x);
                    if (ch == ' ' || ch == '.') continue;
                    String spec = palette.get(ch);
                    if (spec == null) {
                        throw new IllegalStateException("Template " + id + " unmapped char '" + ch + "'");
                    }
                    String[] cInfo = (containerMap != null) ? containerMap.get(ch) : null;
                    if (cInfo != null) {
                        addBlock(t, x, y, z, spec, cInfo[0], Integer.parseInt(cInfo[1]), Integer.parseInt(cInfo[2]));
                    } else {
                        addBlock(t, x, y, z, spec);
                    }
                }
            }
        }
        return t;
    }

    private static void reg(TemplateDef t) {
        TEMPLATES.put(t.id, t);
    }

    private static void buildAll() {
        // 1. Classic Dispenser-Fed Reusable Water TNT Cannon
        // z=0..8, x=0..2, y=0..2 (3x3x9)
        {
            Map<Character, String> p = new HashMap<>();
            p.put('S', "smooth_stone");
            p.put('O', "obsidian");
            p.put('W', "water");
            p.put('L', "smooth_stone_slab[type=bottom]");
            p.put('B', "stone_button[face=floor,facing=north]");
            p.put('R', "redstone_wire");
            p.put('P', "repeater[facing=south,delay=4]");
            p.put('E', "dispenser[facing=east]");
            p.put('D', "dispenser[facing=down]");
            Map<Character, String[]> c = new HashMap<>();
            c.put('E', new String[]{"tnt", "64", "9"});
            c.put('D', new String[]{"tnt", "64", "9"});
            String[][] layers = {
                { // y=0 base
                    "SSS", "SSS", "SSS", "SSS", "SSS", "SSS", "SSS", "SSS", "SSS"
                },
                { // y=1 barrel
                    "SSS",
                    "SWS",
                    "E.S",
                    "E.S",
                    "E.S",
                    "E.S",
                    "S.S",
                    "S.S",
                    "SLS"
                },
                { // y=2 wiring & muzzle dispenser
                    "B..",
                    "R.R",
                    "R.P",
                    "R.P",
                    "R.P",
                    "R.P",
                    "..P",
                    "..P",
                    ".DR"
                }
            };
            // Fix delay line feeding (1,2,8) dispenser from (2,2,8): (2,2,7)=P, (2,2,8)=R, (1,2,8)=D
            layers[2][0] = "BS.";
            layers[2][1] = "R.R";
            layers[2][8] = ".DR";
            // Actually at z=0: x=0 has button 'B' on top of S, x=1 has wire 'R' connecting x=0 and x=2!
            // Let's use 'R' at (1,2,0) and (2,2,0) so button at (0,2,0) powers both rails!
            layers[2][0] = "BRR";
            layers[2][2] = "R.P";
            layers[2][3] = "R.P";
            layers[2][4] = "R.P";
            layers[2][5] = "R.P";
            layers[2][6] = "..P";
            layers[2][7] = "..P";
            layers[2][8] = ".DR";
            reg(fromLayers("tpl_tnt_cannon", "经典水流TNT大炮", "Classic Water TNT Cannon",
                    "红石大炮", "按后方按钮发射，内置576发TNT可连发", 0xE53935, layers, p, c));
        }

        // 2. Long-Range 8-Charge Heavy TNT Cannon (5x3x9)
        {
            Map<Character, String> p = new HashMap<>();
            p.put('S', "obsidian");
            p.put('B', "stone_button[face=floor,facing=north]");
            p.put('R', "redstone_wire");
            p.put('P', "repeater[facing=south,delay=4]");
            p.put('W', "water");
            p.put('L', "smooth_stone_slab[type=bottom]");
            p.put('E', "dispenser[facing=east]");
            p.put('Q', "dispenser[facing=west]");
            p.put('D', "dispenser[facing=down]");
            Map<Character, String[]> c = new HashMap<>();
            c.put('E', new String[]{"tnt", "64", "9"});
            c.put('Q', new String[]{"tnt", "64", "9"});
            c.put('D', new String[]{"tnt", "64", "9"});
            String[][] layers = {
                {
                    "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS"
                },
                {
                    ".SSS.",
                    ".SWS.",
                    ".E.QS",
                    ".E.QS",
                    ".E.QS",
                    ".E.QS",
                    ".S.SS",
                    ".S.SS",
                    ".SLSS"
                },
                {
                    ".BRRR",
                    ".R.RR",
                    ".R.RP",
                    ".R.RP",
                    ".R.RP",
                    ".R.RP",
                    "....P",
                    "....P",
                    "..DRR"
                }
            };
            // On x=2, at z=8: (2,2,8)=D, (3,2,8)=R, (4,2,8)=R; at x=3, z=2..5: Q is at x=3,y=1!
            // Putting R on (3,2,2..5) powers Q directly; delay line is along x=4!
            layers[2][0] = ".BRRR";
            layers[2][1] = ".R.RR";
            layers[2][2] = ".R.RP";
            layers[2][3] = ".R.RP";
            layers[2][4] = ".R.RP";
            layers[2][5] = ".R.RP";
            layers[2][6] = "....P";
            layers[2][7] = "....P";
            layers[2][8] = "..DRR";
            // Need solid blocks under x=4, z=1..8 at y=1 for repeaters/wire!
            layers[1][0] = ".SSSS";
            layers[1][1] = ".SWSS";
            layers[1][8] = ".SLSS";
            reg(fromLayers("tpl_long_range_cannon", "超远程8联装重型TNT大炮", "Long-Range 8-Charge TNT Cannon",
                    "红石大炮", "按后方按钮发射8倍装药超远程炮弹", 0xB71C1C, layers, p, c));
        }

        // 3. Rapid-Fire Automatic TNT Autocannon (5x3x9)
        {
            Map<Character, String> p = new HashMap<>();
            p.put('S', "iron_block");
            p.put('O', "obsidian");
            p.put('W', "water");
            p.put('L', "smooth_stone_slab[type=bottom]");
            p.put('V', "lever[face=floor,facing=north]");
            p.put('R', "redstone_wire");
            p.put('C', "comparator[facing=south,mode=subtract]");
            p.put('P', "repeater[facing=south,delay=4]");
            p.put('T', "repeater[facing=east,delay=1]");
            p.put('E', "dispenser[facing=east]");
            p.put('D', "dispenser[facing=down]");
            Map<Character, String[]> c = new HashMap<>();
            c.put('E', new String[]{"tnt", "64", "9"});
            c.put('D', new String[]{"tnt", "64", "9"});
            // Comparator clock at z=0..2: lever at (0,1,0) -> wire (0,1,1) -> comparator(south) at (1,1,1) -> wire loop
            String[][] layers = {
                {
                    "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS"
                },
                {
                    "V.OOO",
                    "RROWO",
                    "RRE.O",
                    "SSS.O",
                    "S.E.O",
                    "S.E.O",
                    "S.O.O",
                    "S.O.O",
                    "S.OLO"
                },
                {
                    ".....",
                    "..C..",
                    "..R..",
                    ".....",
                    ".....",
                    ".....",
                    ".....",
                    ".....",
                    "....."
                }
            };
            // Let's make the rapid-fire clock super clean and unambiguous on y=1/y=2:
            // Lever at (0,2,0) on S(0,1,0); comparator clock on y=2 at z=0..2; rails at z=3..8!
            String[][] rfLayers = {
                {
                    "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS"
                },
                {
                    "SSSSS",
                    "SSWSS",
                    "SSE.S",
                    "SSE.S",
                    "SSE.S",
                    "SSS.S",
                    "SSS.S",
                    "SSS.S",
                    "SSSLS"
                },
                {
                    "VR...",
                    "CR...",
                    "RRR..",
                    "..R.P",
                    "..R.P",
                    "..R.P",
                    "....P",
                    "....P",
                    "...DR"
                }
            };
            // Wait: at z=0..2, lever at (0,2,0) powers comparator[facing=south] at (0,2,1)?
            // Comparator[facing=south] takes input from SOUTH (+z=2), outputs NORTH (-z=0)!
            // So put lever at (0,2,2), comparator[facing=south,mode=subtract] at (0,2,1), wire at (0,2,0),(1,2,0),(1,2,1) feeding side!
            // Then output from (0,2,0) goes RIGHT along z=0: (1,2,0) -> (2,2,0) -> (4,2,0) and forward!
            //Wait: if (1,2,0) is part of comparator side loop AND output, let's put comparator at (0,2,1) facing NORTH (inputs at z=0, outputs at z=2)!
            p.put('C', "comparator[facing=north,mode=subtract]");
            rfLayers[2][0] = "V...."; // (0,2,0) lever -> powers (0,2,1) comparator!
            rfLayers[2][1] = "CR..."; // (0,2,1) comparator outputs SOUTH to (0,2,2); side input from (1,2,1)
            rfLayers[2][2] = "RRR.R"; // (0,2,2) wire -> (1,2,2) wire -> (1,2,1) wire (loop!) & (2,2,2) -> (4,2,2)
            rfLayers[2][3] = "..R.P"; // (2,2,3..4) powers E dispensers! (4,2,3..7) 5 repeaters @ 4t = 20rt
            rfLayers[2][4] = "..R.P";
            rfLayers[2][5] = "..R.P";
            rfLayers[2][6] = "....P";
            rfLayers[2][7] = "....P";
            rfLayers[2][8] = "...DR"; // (3,2,8)=D over L(3,1,8)! (4,2,8)=R powers D!
            // Align channel at x=3, E dispensers at x=2, delay at x=4:
            rfLayers[1][1] = "SSWSS";
            rfLayers[1][2] = "SS.SS";
            rfLayers[1][3] = "SS.SS";
            rfLayers[1][4] = "SS.SS";
            rfLayers[1][5] = "SS.SS";
            rfLayers[1][6] = "SS.SS";
            rfLayers[1][7] = "SS.SS";
            rfLayers[1][8] = "SSSLS";
            // Put E at x=2, channel at x=3!
            rfLayers[1][1] = "SSWSS";
            rfLayers[1][2] = "SE.SS";
            rfLayers[1][3] = "SE.SS";
            rfLayers[1][4] = "SE.SS";
            rfLayers[1][5] = "SS.SS";
            rfLayers[1][6] = "SS.SS";
            rfLayers[1][7] = "SS.SS";
            rfLayers[1][8] = "SSSLS";
            // Actually channel is x=3, so W must be at x=3 (SSSW S):
            for (int z = 1; z <= 8; z++) rfLayers[1][z] = "SSS.S";
            rfLayers[1][1] = "SSSWS";
            rfLayers[1][2] = "SSE.S";
            rfLayers[1][3] = "SSE.S";
            rfLayers[1][4] = "SSE.S";
            rfLayers[1][8] = "SSSLS";
            // At z=2, y=2: (2,2,2) feeds (2,2,3..4); need (3,2,2) or (2,2,2) -> (4,2,2):
            rfLayers[2][2] = "RRRRR";
            reg(fromLayers("tpl_rapid_fire_cannon", "全自动连发TNT机关炮", "Rapid-Fire TNT Autocannon",
                    "红石大炮", "拨动后方拉杆即可全自动连射TNT炮弹", 0xFF5722, rfLayers, p, c));
        }

        // 4. High-Speed Arrow Gatling Cannon (5x3x5)
        {
            Map<Character, String> p = new HashMap<>();
            p.put('S', "chiseled_stone_bricks");
            p.put('G', "glass");
            p.put('V', "lever[face=floor,facing=north]");
            p.put('C', "comparator[facing=north,mode=subtract]");
            p.put('R', "redstone_wire");
            p.put('D', "dispenser[facing=north]");
            Map<Character, String[]> c = new HashMap<>();
            c.put('D', new String[]{"arrow", "64", "9"});
            String[][] layers = {
                {
                    "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS"
                },
                {
                    "SSSSS",
                    "SSSSS",
                    "SSSSS",
                    "DDDDD",
                    "G...G"
                },
                {
                    "..V..",
                    ".RC..",
                    ".RR..",
                    "RRRRR",
                    "....."
                }
            };
            // Lever at (2,2,0) powers comparator[facing=north] at (2,2,1).
            // Output at (2,2,2) -> (1,2,2) -> (1,2,1) (feeds side of comparator!) AND (2,2,2) -> (2,2,3) -> row of 5 dispensers!
            reg(fromLayers("tpl_arrow_cannon", "高速五联装箭矢加特林炮", "5-Barrel Arrow Gatling Cannon",
                    "红石大炮", "拨动拉杆每0.2秒齐射5发箭矢（共2880发）", 0xFF9800, layers, p, c));
        }

        // 5. Firework Artillery Battery (7x3x4)
        {
            Map<Character, String> p = new HashMap<>();
            p.put('S', "smooth_stone");
            p.put('L', "redstone_lamp");
            p.put('B', "stone_button[face=floor,facing=north]");
            p.put('R', "redstone_wire");
            p.put('P', "repeater[facing=east,delay=2]");
            p.put('D', "dispenser[facing=up]");
            Map<Character, String[]> c = new HashMap<>();
            c.put('D', new String[]{"firework_rocket", "64", "9"});
            String[][] layers = {
                {
                    "SSSSSSS", "SSSSSSS", "SSSSSSS", "SSSSSSS"
                },
                {
                    "S.S.S.S",
                    "DLDLDLD",
                    "S.S.S.S",
                    "SSSSSSS"
                },
                {
                    "B......",
                    "RPRPRPR",
                    ".......",
                    "......."
                }
            };
            // Wait: repeater[facing=east] receives from EAST (+x) and outputs WEST (-x)!
            // To travel LEFT->RIGHT (+x), repeater must be facing=west!
            p.put('P', "repeater[facing=west,delay=2]");
            // And at z=1: (0,1,1)=D, (1,1,1)=L, (2,1,1)=D, (3,1,1)=L, (4,1,1)=D, (5,1,1)=L, (6,1,1)=D
            // On y=2: (0,2,0)=B -> (0,2,1)=R (powers D0) -> (1,2,1)=P -> (2,2,1)=R (powers D1) -> ...
            reg(fromLayers("tpl_firework_artillery", "波浪烟花礼炮阵列", "Firework Artillery Battery",
                    "红石大炮", "按下按钮触发4门烟花炮波浪齐射", 0xE040FB, layers, p, c));
        }

        // 6. Vertical Siege TNT Mortar (5x4x6)
        {
            Map<Character, String> p = new HashMap<>();
            p.put('S', "obsidian");
            p.put('G', "glass");
            p.put('W', "water");
            p.put('B', "stone_button[face=floor,facing=north]");
            p.put('R', "redstone_wire");
            p.put('P', "repeater[facing=south,delay=4]");
            p.put('N', "dispenser[facing=north]");
            p.put('E', "dispenser[facing=east]");
            p.put('Q', "dispenser[facing=west]");
            p.put('D', "dispenser[facing=down]");
            Map<Character, String[]> c = new HashMap<>();
            c.put('N', new String[]{"tnt", "64", "9"});
            c.put('E', new String[]{"tnt", "64", "9"});
            c.put('Q', new String[]{"tnt", "64", "9"});
            c.put('D', new String[]{"tnt", "64", "9"});
            String[][] layers = {
                {
                    "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS"
                },
                { // y=1 mortar pit
                    "SSSSS",
                    "SSWSS",
                    "SE.QS",
                    "SSNSS",
                    "SSSSS",
                    "SSSSS"
                },
                { // y=2 ring wire + delay
                    "BRR.S",
                    "RRR.P",
                    "R.R.P",
                    "RRR.P",
                    "S.S.P",
                    "SS..P"
                },
                { // y=3 overhead payload dispenser at (2,3,2)
                    ".....",
                    ".....",
                    "..D.R",
                    "..R.R",
                    "..R.R",
                    "....R"
                }
            };
            // Wait: at y=1, center pit is (2,1,2) with W at (2,1,1) flowing into (2,1,2)?
            // Actually N is at (2,1,3) facing north -> drops TNT into (2,1,2)!
            // E is at (1,1,2) facing east -> drops TNT into (2,1,2)!
            // Q is at (3,1,2) facing west -> drops TNT into (2,1,2)!
            // Wait: water at (2,1,1) flows into (2,1,2)! And (2,3,2)=D drops projectile TNT into (2,1,2)!
            // Let's trace y=2 delay: (0,2,0)=B -> (1,2,0)=R -> (2,2,0)=R -> (3,2,0)=R -> (4,2,0)=R -> (4,2,1..5) repeaters -> wait:
            // Let's keep (3,2,0)=R, (4,2,0)=R, (4,2,1..5)=P(facing=south), and on y=3 at z=5: (4,3,5)? No, y=2 at (4,2,5) is P! Put S at (4,2,5)??
            // Fix: put 4 repeaters at z=1..4 on x=4, then (4,2,5)=S with R on (4,3,5)? Repeaters on (4,2,1..4) power (4,2,5)=S!
            // Wait: (3,2,3)=R is right next to (4,2,3)=P! No interference because repeater only inputs from behind.
            // Better: put S at (4,2,5), on y=3 put R on (4,3,5), (3,3,5)=P(east), (2,3,5)=R, (2,3,4)=R, (2,3,3)=R, (2,3,2)=D!
            layers[2][0] = "BRRRR";
            layers[2][1] = "RRR.P";
            layers[2][2] = "R.R.P";
            layers[2][3] = "RRR.P";
            layers[2][4] = "S.S.P";
            layers[2][5] = "SS..S";
            layers[3][2] = "..D..";
            layers[3][3] = "..R..";
            layers[3][4] = "..R..";
            layers[3][5] = "..RRR";
            // (4,2,4)=P(facing=south) outputs SOUTH into (4,2,5)=S! Wait: (4,2,5)=S strongly powered by repeater, powers (4,3,5)=R!
            // Then (4,3,5)=R -> (3,3,5)=R -> (2,3,5)=R -> (2,3,4)=R -> (2,3,3)=R -> (2,3,2)=D!
            // Let's make sure blocks exist under (3,3,5), (2,3,5), (2,3,4), (2,3,3): at y=2: (3,2,5)=S, (2,2,5)=S, (2,2,4)=S, (2,2,3)=R(wait: (2,2,3) has R on y=2, not solid!).
            // Put (2,2,3) as S? No, (2,1,3) is N! Put wire around (2,3,3) via x=3: (3,2,3)=S, (3,2,4)=S, (3,2,5)=S -> path at x=3, y=3!
            layers[2][2] = "R.R.P";
            layers[2][3] = "RRRSP";
            layers[2][4] = "S.SSP";
            layers[2][5] = "SS.SS";
            layers[3][2] = "..DR.";
            layers[3][3] = "...R.";
            layers[3][4] = "...R.";
            layers[3][5] = "...RR";
            //Wait: (3,2,3)=S, (2,2,3)=R (wire on top of N at (2,1,3)!). And at y=3: (4,3,5)=R -> (3,3,5)=R -> (3,3,4)=R -> (3,3,3)=R -> (3,3,2)=R -> (2,3,2)=D!
            //Wait: check (3,2,2)=R on y=2, so (3,3,2) has R under it! Instead of (3,3,2), put (2,3,2)=D next to (3,3,2)? Need solid block under (3,3,2), OR move D to (2,3,2) fed from (2,3,3) over S(2,2,3), and feed N(2,1,3) from (1,2,3)!
            // Even cleaner: use 1 repeater at (3,3,5) [facing=east] over S(3,2,5), then (2,3,5)=R over S(2,2,5), (2,3,4)=R over S(2,2,4), (2,3,3)=S? No, D at (2,3,2) needs 1 block at (2,3,3) which sits on (2,2,3)=S, and N(2,1,3) gets powered by (2,2,3)=S? Wait: if (2,2,3)=S and (2,3,3)=R, R weakly powers (2,2,3)=S which powers N(2,1,3) TOO EARLY? No, (2,3,3)=R is delayed! To isolate N(2,1,3), put (2,2,3)=G (glass!) — glass doesn't conduct redstone down to N, while holding R on top! And power N(2,1,3) directly from (1,2,3)=R!
            layers[2][3] = "R.RGP"; // (0,2,3)=R, (1,2,3) wait: (1,1,3)=S, (2,1,3)=N -> put R at (1,2,3) to power (2,1,3) via adjacent? No, R on (1,2,3) powers (1,1,3)=S -> powers N(2,1,3)!
            layers[2][3] = "RRGGP"; // Wait: (2,2,3)=G, (3,2,3)=S? Make (1,2,3)=R (powers S(1,1,3) -> N(2,1,3)), (2,2,3)=G (holds R at (2,3,3) without powering N!), (3,2,3)=G.
            layers[2][2] = "R.R.P";
            layers[2][3] = "RRGGP";
            layers[2][4] = "S.SSP";
            layers[2][5] = "SS.SS";
            layers[3][2] = "..D..";
            layers[3][3] = "..R..";
            layers[3][4] = "..R..";
            layers[3][5] = "..RRR";
            // Trace: (4,2,4)=P -> (4,2,5)=S -> (4,3,5)=R -> (3,3,5)=R -> (2,3,5)=R -> (2,3,4)=R -> (2,3,3)=R -> (2,3,2)=D!
            // And propellant: B(0,2,0) -> R(0,2,1..3) -> (0,2,1)=R powers E(1,1,2) via (1,2,2)=R! Wait: (1,2,2) was '.'! Put R at (1,2,1) -> powers E(1,1,2) directly! And R(2,2,1)? No, (2,2,1)=R powers S(2,1,1)? No, (2,1,1)=W! Put R at (3,2,1) to power Q(3,1,2)!
            layers[2][1] = "RRR.P";
            layers[2][2] = "R.R.P";
            // (1,2,1)=R sits on (1,1,1)=S, next to (1,2,2)? Put (1,2,2)=R on E(1,1,2), (3,2,2)=R on Q(3,1,2), (1,2,3)=R on (1,1,3)=S (powers N(2,1,3))!
            layers[2][1] = "R.R.P";
            layers[2][2] = "RRR.P"; // wait: (2,2,2)=air!
            layers[2][2] = "R.R.P"; // (1,2,2)=., (3,2,2)=R? Let's make x=1..3 at z=2: (1,2,2)=R (on E), (2,2,2)=., (3,2,2)=R (on Q) -> "RR.RP"!
            layers[2][1] = "R.R.P";
            layers[2][2] = "RR.RP";
            layers[2][3] = "RRGGP";
            reg(fromLayers("tpl_tnt_mortar", "高抛垂直攻城迫击炮", "Vertical Siege TNT Mortar",
                    "红石大炮", "按下按钮高抛发射垂直重型TNT炮弹", 0xD84315, layers, p, c));
        }

        // 7. Sky Orbital Railgun (天际轨道炮) - Ground Launch Console + 44-block Torch Tower + High-Altitude 9x9 Orbital Strike Ring
        {
            int w = 11, h = 48, l = 21;
            TemplateDef t = new TemplateDef("tpl_orbital_railgun", "天际轨道炮红石模板", "Sky Orbital Railgun",
                    "超级武器", "按下控制台按钮，44米高空轨道环阵齐射17发天基TNT轰炸前方空地", 0x00E5FF, w, h, l);
            // Ground Console at z=0..3, x=4..6
            for (int x = 3; x <= 7; x++) {
                for (int z = 0; z <= 3; z++) {
                    addBlock(t, x, 0, z, "obsidian");
                }
            }
            addBlock(t, 5, 1, 0, "iron_block");
            addBlock(t, 5, 2, 0, "stone_button[face=floor,facing=north]");
            addBlock(t, 4, 1, 0, "redstone_lamp");
            addBlock(t, 6, 1, 0, "redstone_lamp");
            addBlock(t, 5, 1, 1, "iron_block");
            addBlock(t, 5, 2, 1, "redstone_wire");

            // Redstone Torch Tower at (5, y, 2): B0 at y=1, T1 at y=2 ... T22 at y=44 (even -> OFF by default, turns ON on press!)
            addBlock(t, 5, 1, 2, "iron_block");
            for (int k = 1; k <= 22; k++) {
                int ty = k * 2;
                addBlock(t, 5, ty, 2, "redstone_torch");
                if (k < 22) {
                    addBlock(t, 5, ty + 1, 2, "iron_block");
                }
            }
            // Top cap at y=45 over T22(y=44)
            addBlock(t, 5, 45, 2, "iron_block");
            // Sky bridge from z=2 to z=10 at y=45..46
            for (int z = 3; z <= 10; z++) {
                addBlock(t, 5, 45, z, "obsidian");
                addBlock(t, 5, 46, z, (z == 6) ? "repeater[facing=south,delay=1]" : "redstone_wire");
            }
            // High-altitude 9x9 Orbital Strike Ring at y=45, centered at (5, 45, 14) -> x=1..9, z=10..18
            for (int x = 1; x <= 9; x++) {
                for (int z = 10; z <= 18; z++) {
                    int dx = Math.abs(x - 5);
                    int dz = Math.abs(z - 14);
                    boolean onRing = (dx == 4 || dz == 4) || (dx == 0 && dz <= 4) || (dz == 0 && dx <= 4);
                    boolean isDispenser = ((dx == 3 && dz == 0) || (dx == 0 && dz == 3) || (dx == 3 && dz == 3)
                            || (dx == 2 && dz == 2) || (dx == 0 && dz == 0));
                    if (isDispenser) {
                        addBlock(t, x, 45, z, "dispenser[facing=down]", "tnt", 64, 9);
                        addBlock(t, x, 46, z, "redstone_wire");
                    } else if (onRing || (dx <= 3 && dz <= 3 && (dx == dz || dx == 0 || dz == 0))) {
                        addBlock(t, x, 45, z, ((dx + dz) % 2 == 0) ? "obsidian" : "iron_block");
                        addBlock(t, x, 46, z, "redstone_wire");
                    }
                }
            }
            // Decorative sea lantern corner beacons on orbital platform
            addBlock(t, 1, 46, 10, "sea_lantern");
            addBlock(t, 9, 46, 10, "sea_lantern");
            addBlock(t, 1, 46, 18, "sea_lantern");
            addBlock(t, 9, 46, 18, "sea_lantern");
            // Target landing marker on the ground at z=14
            addBlock(t, 5, 0, 14, "sea_lantern");
            reg(t);
        }

        // 8. Tactical TNT Matrix Array (7x3x9)
        {
            TemplateDef t = new TemplateDef("tpl_nuke_tnt_array", "战术TNT矩阵同步引爆阵", "Tactical TNT Matrix Array",
                    "红石大炮", "按下安全延迟按钮，3秒后同步引爆50枚TNT矩阵", 0xD50000, 7, 3, 10);
            addBlock(t, 3, 0, 0, "obsidian");
            addBlock(t, 3, 1, 0, "stone_button[face=floor,facing=north]");
            for (int z = 1; z <= 4; z++) {
                addBlock(t, 3, 0, z, "obsidian");
                addBlock(t, 3, 1, z, (z <= 3) ? "repeater[facing=south,delay=4]" : "redstone_wire");
            }
            for (int x = 1; x <= 5; x++) {
                for (int z = 5; z <= 9; z++) {
                    addBlock(t, x, 0, z, "tnt");
                    addBlock(t, x, 1, z, "tnt");
                    addBlock(t, x, 2, z, "redstone_wire");
                }
            }
            // Bridge wire up to y=2 at z=4..5
            addBlock(t, 3, 1, 4, "obsidian");
            addBlock(t, 3, 2, 4, "redstone_wire");
            addBlock(t, 3, 0, 3, "obsidian");
            addBlock(t, 3, 1, 3, "repeater[facing=south,delay=4]");
            reg(t);
        }

        // 9. Cluster Scatter 3-Channel TNT Cannon (7x3x8)
        {
            Map<Character, String> p = new HashMap<>();
            p.put('S', "smooth_stone");
            p.put('W', "water");
            p.put('L', "smooth_stone_slab[type=bottom]");
            p.put('B', "stone_button[face=floor,facing=north]");
            p.put('R', "redstone_wire");
            p.put('P', "repeater[facing=south,delay=4]");
            p.put('D', "dispenser[facing=down]");
            Map<Character, String[]> c = new HashMap<>();
            c.put('D', new String[]{"tnt", "64", "9"});
            String[][] layers = {
                {
                    "SSSSSSS", "SSSSSSS", "SSSSSSS", "SSSSSSS", "SSSSSSS", "SSSSSSS", "SSSSSSS", "SSSSSSS"
                },
                {
                    "SSSSSSS",
                    "SW.W.WS",
                    "S.S.S.S",
                    "S.S.S.S",
                    "S.S.S.S",
                    "S.S.S.S",
                    "S.S.S.S",
                    "SLSLSLS"
                },
                {
                    "BRRRRRS",
                    "RD.D.DP",
                    ".D.D.DP",
                    ".D.D.DP",
                    "......P",
                    "......P",
                    "......S",
                    ".D.D.DR"
                }
            };
            // Wait: at z=7: (1,2,7)=D, (3,2,7)=D, (5,2,7)=D! Connect them across (1..6,2,7)=R!
            // Actually if (2,2,7)=R and (4,2,7)=R and (6,2,7)=R:
            // At z=6, (6,2,6)=S with R on (6,2,6)? No, put P at z=1..5 on x=6, then (6,2,6)=R -> (6,2,7)=R -> (5,2,7)=D, (4,2,7)=R, (3,2,7)=D, (2,2,7)=R, (1,2,7)=D!
            // And propellant D[facing=down] at x=1,3,5 z=2..3 (above water!) powered by wire on top? No, wire can't sit ON TOP of D if D is at y=2!
            // Put propellant D at y=2 with R on z=1,3? Wait: put propellant D at (1,2,2), (3,2,2), (5,2,2), and wire at z=1 `(1,2,1),(2,2,1),(3,2,1),(4,2,1),(5,2,1)` directly powering them!
            layers[2][0] = "BRRRRRR";
            layers[2][1] = "RRRRRRP";
            layers[2][2] = ".D.D.DP";
            layers[2][3] = ".D.D.DP";
            layers[2][4] = "......P";
            layers[2][5] = "......P";
            layers[2][6] = "......R";
            layers[2][7] = ".DRDRDR";
            // Need wire along z=2..3? Put R at (0,2,2)=R, (2,2,2)=R, (4,2,2)=R and z=3 (0,2,3)=R, (2,2,3)=R, (4,2,3)=R!
            layers[1][2] = "S.S.S.S"; // water flows along x=1,3,5!
            layers[2][2] = "RDRDRDP";
            layers[2][3] = "RDRDRDP";
            //Wait: at (0,2,2) and (2,2,2) and (4,2,2), R sits on S(0,1,2), S(2,1,2), S(4,1,2) and powers D at (1,2,2), (3,2,2), (5,2,2)!
            // And at z=7, (2,2,7)=R needs a block under it: put S at (2,1,7) and (4,1,7) and (6,1,7)!
            layers[1][7] = "SLSLSLS";
            // Wait: in "SLSLSLS", x=0=S, x=1=L(slab), x=2=S, x=3=L, x=4=S, x=5=L, x=6=S -> (2,1,7), (4,1,7), (6,1,7) ARE solid 'S'!
            // And at z=6, (6,1,6)=S holds R(6,2,6)!
            reg(fromLayers("tpl_scatter_cannon", "三联装广域散射TNT炮", "Triple-Barrel Scatter TNT Cannon",
                    "红石大炮", "按下按钮三通道同步齐射散射TNT弹幕", 0xFF7043, layers, p, c));
        }

        // 10. 2x2 Hidden Flush Piston Door (7x5x5)
        {
            TemplateDef t = new TemplateDef("tpl_piston_door_2x2", "2x2 隐藏式粘性活塞门", "2x2 Flush Sticky Piston Door",
                    "红石机关", "踩踏前方/后方压力板即可自动开启2x2活塞门", 0x4CAF50, 7, 5, 5);
            // Solid floor at y=0, doorway floor at y=1, opening at x=2..3, y=2..3, z=2? Let's center: x=3..4? Width 7 -> x=0..6, center=3,4?
            // Let's use width 7: x=2,3? Let's use width 8 for symmetric 2x2 center!
            t = new TemplateDef("tpl_piston_door_2x2", "2x2 隐藏式粘性活塞门", "2x2 Flush Sticky Piston Door",
                    "红石机关", "踩踏前方或后方石质压力板自动开启2x2活塞门", 0x4CAF50, 8, 5, 5);
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 5; z++) {
                    addBlock(t, x, 0, z, "smooth_stone");
                    addBlock(t, x, 1, z, "smooth_stone");
                }
            }
            // Underfloor redstone trench at y=1 (carve y=1 wire channel, keep y=0 floor):
            // Re-build cleanly: y=0 = full base, y=1 = wiring layer, y=2 = walking floor!
            t.blocks.clear();
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 5; z++) {
                    addBlock(t, x, 0, z, "smooth_stone");
                    if (z != 1 && z != 3 && !(z == 2 && (x == 0 || x == 7))) {
                        addBlock(t, x, 2, z, "smooth_stone");
                    }
                }
            }
            // Fill walking floor y=2 everywhere except wall/wiring holes
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 5; z++) {
                    addBlock(t, x, 2, z, "smooth_stone");
                }
            }
            // Door frame at z=2, y=3..5
            addBlock(t, 2, 3, 2, "chiseled_stone_bricks");
            addBlock(t, 2, 4, 2, "chiseled_stone_bricks");
            addBlock(t, 5, 3, 2, "chiseled_stone_bricks");
            addBlock(t, 5, 4, 2, "chiseled_stone_bricks");
            for (int x = 2; x <= 5; x++) addBlock(t, x, 5, 2, "chiseled_stone_bricks");
            // Sticky pistons at x=1 (east) & x=6 (west), y=3..4, z=2, pushing glass blocks at x=2? Wait: frame is at x=2!
            // Move frame to x=0..7: pistons at x=1(east) push blocks at x=2 -> into x=3! Pistons at x=6(west) push blocks at x=5 -> into x=4!
            t.blocks.clear();
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 5; z++) {
                    addBlock(t, x, 0, z, "smooth_stone"); // solid subfloor
                    addBlock(t, x, 2, z, "smooth_stone"); // floor
                }
            }
            // Stepping stairs at z=-? No, use z=0 & z=4 as stairs up to y=2? Actually put y=1 solid around perimeter or oak_slab at y=1?
            // Easy: stairs at z=0 and z=4 at y=1? Wait: pressure plates at (3,3,1) & (4,3,1) and (3,3,3) & (4,3,3)!
            // Let's put y=2 as floor (with oak_stairs/slabs at y=1? No, y=1 is 1 block high, player can just jump or use stairs at z=0,4? Better: y=1 IS wiring on y=0, y=2 IS floor, and add slabs at z=0/z=4? Inside 8x5: keep z=0 as smooth_stone_slab[type=bottom] at y=2? No, make length 7: z=0 stairs, z=1..5 platform, z=6 stairs!).
            t = new TemplateDef("tpl_piston_door_2x2", "2x2 隐藏式粘性活塞门", "2x2 Flush Sticky Piston Door",
                    "红石机关", "踩踏门前或门后石质压力板即可自动开门", 0x4CAF50, 8, 6, 7);
            for (int x = 0; x < 8; x++) {
                for (int z = 1; z <= 5; z++) {
                    addBlock(t, x, 0, z, "smooth_stone");
                    addBlock(t, x, 2, z, "smooth_stone");
                }
                // Stairs at z=0 and z=6
                addBlock(t, x, 0, 0, "smooth_stone");
                addBlock(t, x, 1, 0, "smooth_stone_slab[type=top]");
                addBlock(t, x, 0, 6, "smooth_stone");
                addBlock(t, x, 1, 6, "smooth_stone_slab[type=top]");
            }
            // Pressure plates at (3,3,2), (4,3,2) and (3,3,4), (4,3,4)
            addBlock(t, 3, 3, 2, "stone_pressure_plate");
            addBlock(t, 4, 3, 2, "stone_pressure_plate");
            addBlock(t, 3, 3, 4, "stone_pressure_plate");
            addBlock(t, 4, 3, 4, "stone_pressure_plate");
            // Underfloor wiring at y=1: pressure plates power (3,2,2),(4,2,2) & (3,2,4),(4,2,4) -> redstone_wire at (3,1,2),(4,1,2),(3,1,4),(4,1,4) -> across x=1..6 at z=1,5 -> into torches at (0,3,3) & (7,3,3)?
            // Wait: if torch sits on (0,2,3), power (0,1,3) via repeater pointing into (0,2,3)? No, a torch on top of block B turns OFF when B is powered!
            // If B is at (0,2,3) and repeater at (1,1,3) points WEST into (1,1,3)? No, repeater at y=1 doesn't power block at y=2!
            // Put repeater at (1,1,3) pointing WEST into solid block (0,1,3), and put redstone_torch on TOP of (0,1,3) at (0,2,3)? No, floor is y=2, pistons are at y=3..4!
            // So put solid block at (0,2,3), repeater at (1,2,3)? No, floor is y=2! Keep wiring at y=1:
            // Put redstone_wire at y=1 under (3,2,2): wait, if (3,2,2) is solid block with pressure plate on top (y=3), (3,2,2) powers wire DIRECTLY below it at (3,1,2)!
            // Then wire runs at y=1 along z=1 (or z=2) to x=0 and x=7:
            for (int x = 1; x <= 6; x++) {
                addBlock(t, x, 1, 2, "redstone_wire");
                addBlock(t, x, 1, 4, "redstone_wire");
            }
            addBlock(t, 1, 1, 3, "redstone_wire");
            addBlock(t, 6, 1, 3, "redstone_wire");
            // At (0,1,3) & (7,1,3): put solid block? No, (0,1,3) IS smooth_stone; put repeater at (1,1,3) or wire at (1,1,3) pointing into (0,1,3)!
            // Wait: wire at (1,1,3) connects to (1,1,2) & (1,1,4) AND runs straight into (0,1,3) ONLY if there's a repeater at (1,1,3) [facing=east, i.e. outputs WEST into (0,1,3)]!
            // Let's check: (1,1,3) = repeater[facing=east] -> inputs from (2,1,3) or (1,1,2)? Repeater ONLY accepts input from BEHIND (EAST, x=2)!
            // So put (2,1,3) = redstone_wire (connects to (2,1,2) & (2,1,4)), (1,1,3) = repeater[facing=east,delay=1] -> strongly powers (0,1,3) = smooth_stone!
            // On TOP of (0,1,3) put redstone_torch at (0,2,3), and on TOP of that put smooth_stone at (0,3,3)!
            // Wait: (0,2,3) redstone_torch powers (0,3,3) smooth_stone, which powers bottom piston (1,3,3) AND top-back block (0,4,3)?? No, (0,3,3) powers (1,3,3) directly, and if we put redstone_wire on (0,4,3)?? No, put (0,3,3)=torch? Better:
            // (0,1,3)=smooth_stone -> (0,2,3)=redstone_torch (powers (0,3,3)=smooth_stone? Yes! AND does (0,3,3) power (1,3,3) piston? YES! Does (0,3,3) power (1,4,3) piston? NO, unless (0,4,3) has wire/block!).
            // Put (0,2,3)=smooth_stone? No: (0,1,3)=smooth_stone, (0,2,3)=redstone_torch, (0,3,3)=smooth_stone, (0,4,3)=redstone_wire? No, wire on (0,4,3) is NOT powered by (0,3,3) unless (0,3,3) is strongly powered (it IS strongly powered by torch below it! Wait: a torch at y=2 strongly powers block at y=3, which DOES power redstone_wire at y=4 on top of it!).
            // Let's verify: torch at (0,2,3) -> strongly powers (0,3,3) -> powers BOTH (1,3,3) piston AND (0,4,3) wire -> powers (1,4,3) piston!
            addBlock(t, 2, 1, 3, "redstone_wire");
            addBlock(t, 1, 1, 3, "repeater[facing=east,delay=1]");
            addBlock(t, 0, 1, 3, "smooth_stone");
            addBlock(t, 0, 2, 3, "redstone_torch");
            addBlock(t, 0, 3, 3, "smooth_stone");
            addBlock(t, 0, 4, 3, "redstone_wire");
            // Mirror right side at x=7: (5,1,3)=wire, (6,1,3)=repeater[facing=west], (7,1,3)=stone, (7,2,3)=torch, (7,3,3)=stone, (7,4,3)=wire!
            addBlock(t, 5, 1, 3, "redstone_wire");
            addBlock(t, 6, 1, 3, "repeater[facing=west,delay=1]");
            addBlock(t, 7, 1, 3, "smooth_stone");
            addBlock(t, 7, 2, 3, "redstone_torch");
            addBlock(t, 7, 3, 3, "smooth_stone");
            addBlock(t, 7, 4, 3, "redstone_wire");
            // Remove floor blocks at (0,2,3) and (7,2,3) where torches sit (already placed y=2 floor above, so wait: addBlock overwrites, let's not add floor there, or torch overwrites it in pass 2!).
            // Sticky pistons & glass doors at z=3:
            addBlock(t, 1, 3, 3, "sticky_piston[facing=east]");
            addBlock(t, 1, 4, 3, "sticky_piston[facing=east]");
            addBlock(t, 2, 3, 3, "glass");
            addBlock(t, 2, 4, 3, "glass");
            addBlock(t, 6, 3, 3, "sticky_piston[facing=west]");
            addBlock(t, 6, 4, 3, "sticky_piston[facing=west]");
            addBlock(t, 5, 3, 3, "glass");
            addBlock(t, 5, 4, 3, "glass");
            // Wall framing at z=3
            addBlock(t, 2, 5, 3, "chiseled_stone_bricks");
            addBlock(t, 3, 5, 3, "chiseled_stone_bricks");
            addBlock(t, 4, 5, 3, "chiseled_stone_bricks");
            addBlock(t, 5, 5, 3, "chiseled_stone_bricks");
            addBlock(t, 2, 3, 2, "chiseled_stone_bricks");
            addBlock(t, 2, 4, 2, "chiseled_stone_bricks");
            addBlock(t, 5, 3, 2, "chiseled_stone_bricks");
            addBlock(t, 5, 4, 2, "chiseled_stone_bricks");
            addBlock(t, 2, 3, 4, "chiseled_stone_bricks");
            addBlock(t, 2, 4, 4, "chiseled_stone_bricks");
            addBlock(t, 5, 3, 4, "chiseled_stone_bricks");
            addBlock(t, 5, 4, 4, "chiseled_stone_bricks");
            reg(t);
        }

        // 11. 3x3 Slime/Honey Vault Piston Gate (7x7x4)
        {
            TemplateDef t = new TemplateDef("tpl_piston_door_3x3", "3x3 升降保险库活塞门", "3x3 Vault Piston Gate",
                    "红石机关", "拨动左侧拉杆即可完整升起或降下3x3装甲大门", 0x2E7D32, 7, 7, 4);
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 4; z++) addBlock(t, x, 0, z, "obsidian");
            }
            for (int x = 2; x <= 4; x++) addBlock(t, x, 1, 1, "sticky_piston[facing=up]");
            addBlock(t, 2, 2, 1, "slime_block");
            addBlock(t, 2, 3, 1, "slime_block");
            addBlock(t, 2, 4, 1, "iron_block");
            addBlock(t, 3, 2, 1, "honey_block");
            addBlock(t, 3, 3, 1, "honey_block");
            addBlock(t, 3, 4, 1, "gold_block");
            addBlock(t, 4, 2, 1, "slime_block");
            addBlock(t, 4, 3, 1, "slime_block");
            addBlock(t, 4, 4, 1, "iron_block");
            for (int y = 1; y <= 5; y++) {
                addBlock(t, 1, y, 1, "obsidian");
                addBlock(t, 5, y, 1, "obsidian");
            }
            for (int x = 1; x <= 5; x++) addBlock(t, x, 6, 1, "obsidian");
            for (int x = 1; x <= 5; x++) {
                addBlock(t, x, 2, 0, "smooth_stone");
                addBlock(t, x, 2, 2, "smooth_stone");
            }
            addBlock(t, 0, 1, 1, "smooth_stone");
            addBlock(t, 0, 2, 1, "lever[face=floor,facing=north]");
            addBlock(t, 0, 1, 2, "redstone_wire");
            addBlock(t, 0, 1, 3, "redstone_wire");
            addBlock(t, 1, 1, 3, "redstone_wire");
            addBlock(t, 2, 1, 3, "redstone_wire");
            addBlock(t, 3, 1, 3, "redstone_wire");
            addBlock(t, 4, 1, 3, "redstone_wire");
            addBlock(t, 2, 1, 2, "repeater[facing=south,delay=1]");
            addBlock(t, 3, 1, 2, "repeater[facing=south,delay=1]");
            addBlock(t, 4, 1, 2, "repeater[facing=south,delay=1]");
            reg(t);
        }

        // 12. Hidden Pop-Out Piston Staircase (4x6x6)
        {
            TemplateDef t = new TemplateDef("tpl_hidden_staircase", "墙壁隐藏式弹射红石楼梯", "Hidden Pop-Out Piston Staircase",
                    "红石机关", "拨动墙壁拉杆即可弹出4级隐藏台阶", 0x8D6E63, 4, 6, 6);
            for (int z = 0; z < 6; z++) {
                for (int x = 0; x < 4; x++) addBlock(t, x, 0, z, "smooth_stone");
            }
            // Wall at x=2, y=1..5, z=0..5 (with holes where stairs sit? No, flush wall at x=2, pistons at x=1, stair blocks at x=2!)
            for (int z = 0; z < 6; z++) {
                for (int y = 1; y <= 5; y++) {
                    if (z >= 1 && z <= 4 && y == z) {
                        // Sticky piston at x=1 pushing stair block at x=2!
                        addBlock(t, 1, y, z, "sticky_piston[facing=east]");
                        addBlock(t, 2, y, z, "chiseled_stone_bricks");
                        // Wiring behind piston at x=0!
                        addBlock(t, 0, y, z, "smooth_stone");
                        if (y < 5) addBlock(t, 0, y + 1, z, "redstone_wire");
                    } else {
                        addBlock(t, 2, y, z, "smooth_stone");
                    }
                }
            }
            // Staircase redstone wire climbing y=2..5 at x=0, z=1..4:
            addBlock(t, 0, 1, 0, "smooth_stone");
            addBlock(t, 0, 2, 0, "redstone_wire");
            addBlock(t, 1, 1, 0, "smooth_stone");
            addBlock(t, 2, 2, 0, "stone_bricks");
            addBlock(t, 3, 2, 0, "lever[face=wall,facing=east]");
            // Connect lever at (3,2,0) through (2,2,0) -> (1,2,0) -> (0,2,0) -> climbs up (0,2,1) -> (0,3,2) -> (0,4,3) -> (0,5,4)
            addBlock(t, 1, 2, 0, "redstone_wire");
            addBlock(t, 0, 1, 1, "smooth_stone");
            addBlock(t, 0, 2, 1, "redstone_wire");
            addBlock(t, 0, 2, 2, "smooth_stone");
            addBlock(t, 0, 3, 2, "redstone_wire");
            addBlock(t, 0, 3, 3, "smooth_stone");
            addBlock(t, 0, 4, 3, "redstone_wire");
            addBlock(t, 0, 4, 4, "smooth_stone");
            addBlock(t, 0, 5, 4, "redstone_wire");
            // Wait: (0,2,1) wire powers piston at (1,1,1)? Yes! (0,3,2) powers (1,2,2)? Yes! (0,4,3) powers (1,3,3)? Yes! (0,5,4) powers (1,4,4)? Yes!
            // Actually (0,2,1) is at y=2, piston is at (1,1,1)! A wire on top of (0,1,1) powers (0,1,1) weakly, which does NOT power (1,1,1) unless wire runs adjacent at (0,1,1) OR piston is at y=2!
            // Fix: shift pistons up by 1 (y=1..4 -> y=1..4 at (0,y,z) solid block below wire, so wire at y=z+1 is on block at y=z):
            // Wait: wire at (0,2,1) DOES NOT power (1,1,1) diagonally — it powers (1,2,1)!
            // So put pistons at y = z (z=1..4 -> y=1..4), and put wire at (0, y, z) on block (0, y-1, z)!!
            t.blocks.clear();
            for (int z = 0; z < 6; z++) {
                for (int x = 0; x < 4; x++) addBlock(t, x, 0, z, "smooth_stone");
            }
            for (int z = 0; z < 6; z++) {
                for (int y = 1; y <= 5; y++) {
                    if (z >= 1 && z <= 4 && y == z) {
                        addBlock(t, 1, y, z, "sticky_piston[facing=east]");
                        addBlock(t, 2, y, z, "chiseled_stone_bricks");
                    } else {
                        addBlock(t, 2, y, z, "smooth_stone");
                    }
                }
            }
            // Wire steps at x=0 on top of blocks at y-1:
            // z=1, y=1: wire at (0,1,1) -> adjacent to piston (1,1,1)!
            addBlock(t, 0, 1, 1, "redstone_wire");
            // z=2, y=2: block (0,1,2), wire (0,2,2) -> adjacent to piston (1,2,2)!
            addBlock(t, 0, 1, 2, "smooth_stone");
            addBlock(t, 0, 2, 2, "redstone_wire");
            // z=3, y=3: block (0,2,3), wire (0,3,3) -> adjacent to piston (1,3,3)!
            addBlock(t, 0, 2, 3, "smooth_stone");
            addBlock(t, 0, 3, 3, "redstone_wire");
            // z=4, y=4: block (0,3,4), wire (0,4,4) -> adjacent to piston (1,4,4)!
            addBlock(t, 0, 3, 4, "smooth_stone");
            addBlock(t, 0, 4, 4, "redstone_wire");
            // Connect lever at (3,1,0) -> (2,1,0) -> (1,1,0) -> (0,1,0) -> (0,1,1)!
            addBlock(t, 3, 1, 0, "lever[face=wall,facing=east]");
            addBlock(t, 1, 1, 0, "redstone_wire");
            addBlock(t, 0, 1, 0, "redstone_wire");
            // Notice: redstone_wire climbs up 1 block automatically from (0,1,1) -> (0,2,2) -> (0,3,3) -> (0,4,4)!
            reg(t);
        }

        // 13. 4-Slice Auto Item Sorter (ImpulseSV, 6x5x5)
        {
            TemplateDef t = new TemplateDef("tpl_auto_sorter", "4组全自动漏斗物品分类机", "4-Slice Auto Item Sorter",
                    "红石自动化", "向右侧输入箱放入铁锭/金锭/钻石/绿宝石即可自动分类", 0x2196F3, 6, 5, 5);
            String[] filterItems = {"iron_ingot", "gold_ingot", "diamond", "emerald"};
            for (int x = 0; x < 6; x++) {
                for (int z = 0; z < 5; z++) addBlock(t, x, 0, z, "smooth_stone");
            }
            // Input chest at (5,4,1) feeding hopper pipe LEFT (facing=west) across x=4..1 at y=4, z=1 -> overflow chest at (0,4,1)
            addBlock(t, 5, 3, 1, "smooth_stone");
            addBlock(t, 5, 4, 1, "chest[facing=south]");
            addBlock(t, 0, 3, 1, "smooth_stone");
            addBlock(t, 0, 4, 1, "chest[facing=south]");
            for (int x = 1; x <= 4; x++) {
                // Storage chest at z=1, y=1 (facing south = toward player z=0!)
                addBlock(t, x, 1, 1, "chest[facing=north]");
                // Lower hopper at y=2, z=1 pointing NORTH (into chest? Wait: chest is at y=1, so hopper[facing=down]!)
                addBlock(t, x, 2, 1, "hopper[facing=down]");
                // Sorting hopper at y=3, z=1 pointing SOUTH (into comparator wall, NOT down!)
                addBlock(t, x, 3, 1, "hopper[facing=south]", filterItems[x - 1], 41, 1);
                // Top transport hopper line at y=4, z=1 pointing WEST (toward x=0 overflow chest)
                addBlock(t, x, 4, 1, "hopper[facing=west]");

                // ImpulseSV sorter electronics behind (z=2..4):
                // z=2, y=1: solid block holding redstone_torch on its NORTH face? Better: torch on (x,2,2) locking (x,2,1) hopper!
                addBlock(t, x, 1, 2, "smooth_stone");
                addBlock(t, x, 2, 2, "redstone_wall_torch[facing=north]"); //Wait: attached to block at SOUTH (z=3)! So block at (x,2,3)?
                // Check: redstone_wall_torch[facing=north] at (x,2,2) attaches to block at (x,2,3)!
                // Wait: in ImpulseSV, torch is at (x,2,2) attached to (x,2,3), repeater is at (x,1,3) pointing NORTH into (x,1,2)? Wait: repeater at (x,1,3) [facing=south] outputs NORTH into (x,1,2)!
                // If torch is on (x,1,2) [attached to NORTH side of (x,1,2) -> (x,1,1)? No, (x,1,1) is chest!].
                // Put torch at (x,2,2) attached to (x,2,3) -> repeater at (x,2,4) pointing NORTH into (x,2,3)? No, let's trace exact ImpulseSV:
                // y=1: z=2 solid, z=3 repeater[facing=south] (inputs from z=4, outputs NORTH into z=2 solid!)
                // y=2: z=2 redstone_wall_torch[facing=north]? Wait: if torch is at (x,2,2), it locks hopper at (x,2,1)! To turn OFF that torch when repeater at (x,1,3) turns ON, the torch must be attached to (x,1,2)'s TOP or (x,2,2)'s block!
                // Wait: a redstone_torch sitting ON TOP of (x,1,2) at (x,2,2) is turned OFF when (x,1,2) is powered by repeater at (x,1,3)!
                // YES!! Floor torch at (x,2,2) sitting on (x,1,2) is right next to lower hopper (x,2,1) AND turns OFF when (x,1,2) is powered!
                addBlock(t, x, 2, 2, "redstone_torch");
                addBlock(t, x, 1, 3, "repeater[facing=south,delay=1]"); // outputs NORTH into (x,1,2)!
                addBlock(t, x, 2, 3, "smooth_stone");
                addBlock(t, x, 3, 3, "redstone_wire"); // sits on (x,2,3)
                addBlock(t, x, 2, 4, "smooth_stone");
                addBlock(t, x, 3, 4, "redstone_wire"); // sits on (x,2,4)
                addBlock(t, x, 1, 4, "smooth_stone"); // wire at (x,3,4) doesn't need y=1, just support (x,2,4)
                // Comparator at (x,3,2) reading hopper (x,3,1)! Signal flows NORTH->SOUTH (+z): so comparator[facing=north]!
                addBlock(t, x, 2, 2, "redstone_torch"); // Wait: comparator at (x,3,2) needs solid block under it at (x,2,2), NOT torch!
                //Aha! Move torch to (x,2,1)? No, (x,2,1) is hopper! Move lower hopper + chest forward by 1 or put repeater at (x,1,3) and torch on NORTH side of (x,1,2) -> nope, chest is at (x,1,1)!
                // Classic ImpulseSV puts:
                // y=1: (x,1,1)=chest, (x,1,2)=redstone_torch? No, (x,1,2) has torch on SOUTH face? No:
                // Classic ImpulseSV side view (chest at z=1):
                // y=1: z=1 chest, z=2 torch? No, y=1: z=2 solid, z=3 repeater[facing=south] (powers z=2).
                // y=2: z=1 hopper(down), z=2 redstone_wall_torch[facing=north] attached to z=3? No, torch at z=2 locks hopper(z=1)! If torch is at (x,2,2) attached to (x,2,3), then powering (x,2,3) turns off torch! Wait: how does repeater at (x,1,3) power (x,2,3)? It powers (x,1,2), NOT (x,2,3)!
                // In classic ImpulseSV, the torch is at **(x,2,2) attached to NORTH side of (x,2,3)? NO**:
                // y=0: ...
                // y=1: z=1=chest, z=2=air, z=3=solid, z=4=repeater[facing=south] (points into z=3)!
                // y=2: z=1=hopper(down), z=2=redstone_wall_torch[facing=north] (attached to z=3! Wait: z=3 is solid at y=2? No, repeater is at y=1, z=4, pointing into solid block at y=1, z=3! Torch is at y=2, z=2? No, torch at y=1, z=2 attached to y=1, z=3? No, torch at y=2, z=2 doesn't attach to y=1, z=3!)
                //Look:
                // - y=1: z=1=chest, z=2=repeater[facing=south] (NO, z=2 is right behind chest), z=3=solid, z=4=solid
                // - Put repeater at (x,1,4) [facing=south] -> powers (x,1,3) [solid]!
                // - Put redstone_torch on TOP of (x,1,3) at (x,2,3)? Then (x,2,3) powers (x,3,3) comparator? No!
                // - Put redstone_wall_torch[facing=north] at (x,2,2)? No, put **torch at (x,1,2) [wall_torch facing=north attached to (x,1,3)]**, and put **lower hopper at (x,2,1)**!
                //   WAIT A SECOND! A redstone torch at `(x, 1, 2)` is directly BELOW the lower hopper `(x, 2, 1)`? No, `(x, 2, 1)` is diagonally above `(x, 1, 2)` — a torch ONLY locks a hopper that is **adjacent** or **directly above**? A torch at `(x, 1, 2)` powers `(x, 2, 2)` (air? No, solid block `(x, 2, 2)` -> locks adjacent hopper `(x, 2, 1)`!!)!
                //   YES!! THAT'S IMPULSESV!!
                //   Let's verify every block of ImpulseSV slice (`z=1..4`):
                //   - `y=1`: `z=1` chest, `z=2` `redstone_wall_torch[facing=north]` (attached to `(x,1,3)`!), `z=3` `smooth_stone`, `z=4` `repeater[facing=south]` (wait: input from `z=5`? Let's shift by 1: `z=4` repeater? No, wire is at `y=3, z=4` -> drops down to `y=2, z=5` -> powers `y=1, z=4`!).
                //   - `y=2`: `z=1` `hopper[facing=down]`, `z=2` `smooth_stone` (powered by torch `(x,1,2)` below it -> locks `(x,2,1)` hopper AND holds comparator `(x,3,2)` above it!!), `z=3` `air` (wait: `(x,2,3)` is air, or `smooth_stone`? In ImpulseSV, `(x,3,3)` wire sits on `(x,2,3)` `smooth_stone`! Does `(x,1,2)` torch power `(x,2,3)`? No! Does `(x,1,3)` powered by repeater power `(x,2,3)`? Only weakly, doesn't affect wire on top!).
                //   - Wait: how does wire at `(x,3,4)` reach repeater at `(x,1,4)`?
                //     In ImpulseSV: wire at `(x,3,4)` sits on `(x,2,4)` `smooth_stone`, which is directly ABOVE `(x,1,4)`? No, `(x,2,4)` wire drops to `(x,2,4)`? Put repeater at `(x,1,3)`? No:
                //     - `z=1`: `y=1` chest, `y=2` hopper, `y=3` filter hopper, `y=4` pipe hopper.
                //     - `z=2`: `y=1` `redstone_wall_torch[facing=north]` (attached to `(x,1,3)`), `y=2` `smooth_stone` (locked by torch below, supports comparator), `y=3` `comparator[facing=north]` (reads `(x,3,1)`!).
                //     - `z=3`: `y=1` `smooth_stone` (repeater at `z=4` powers this!), `y=2` `smooth_stone` (supports wire), `y=3` `redstone_wire` (signal 2 when 41 items, signal 3 when 42 items!).
                //     - `z=4`: `y=1` `repeater[facing=south]`? Wait: `y=2` `z=4` has `redstone_wire` on `y=1`? No, in ImpulseSV, `z=4` has `y=2` `redstone_wire` sitting on `y=1`? No: `z=3` `y=3` wire -> `z=4` `y=2` wire (steps down 1 block!) -> `y=1, z=4` `smooth_stone` ->Wait: if `y=2, z=4` has `redstone_wire` on `y=1, z=4` `smooth_stone`, then `y=1, z=3` `repeater[facing=south]` (inputs from `z=4`) receives power from `(x,1,4)` `smooth_stone` ONLY IF `(x,2,4)` `redstone_wire` strongly powers `(x,1,4)`? Wire on top of `(x,1,4)` weakly powers `(x,1,4)`, AND a repeater at `(x,1,3)` DOES read weak power from `(x,1,4)`!!
                //     Let's double check! `z=3` `y=1` = `repeater[facing=south]` (inputs from `(x,1,4)` `smooth_stone`, outputs NORTH into `(x,1,2)`? Wait: if repeater is at `(x,1,3)`, its output is `(x,1,2)`!).
                //     Then where does the torch go?!
                //     Put `(x,1,2)` = `smooth_stone` (powered by repeater `(x,1,3)`), put `(x,2,1)` = `chest`, put torch at `(x,2,2)`?? No:
                //     Put `z=2, y=1` = `redstone_wall_torch[facing=north]` attached to `(x,1,3)`? Then `(x,1,3)` is the block, and repeater is at `(x,1,4)`! And where is the step-down wire? At `(x,2,5)`!
                //     Check: `l=6` (`z=0..5`):
                //     - `(x,1,5)` `smooth_stone`, `(x,2,5)` `redstone_wire` (receives from `(x,3,4)` `redstone_wire`? Wait: `(x,3,4)` and `(x,2,5)` step down 1 block!).
                //     - `(x,1,4)` `repeater[facing=south,delay=1]` (reads `(x,1,5)`, outputs NORTH into `(x,1,3)`!).
                //     - `(x,1,3)` `smooth_stone` (holds wall torch on NORTH face!).
                //     - `(x,1,2)` `redstone_wall_torch[facing=north]` (attached to `(x,1,3)`, powers `(x,2,2)` `smooth_stone`!).
                //     - `(x,2,2)` `smooth_stone` (locks `(x,2,1)` `hopper[facing=down]` AND holds `(x,3,2)` `comparator[facing=north]`!).
                //     - `(x,2,3)` `smooth_stone`, `(x,3,3)` `redstone_wire`.
                //     - `(x,2,4)` `smooth_stone`, `(x,3,4)` `redstone_wire`.
                //     WAIT A SECOND! Verify signal path:
                //     - 41 items in `(x,3,1)` = signal 2 -> reaches `(x,3,3)` (2) and `(x,3,4)` (1), does NOT reach `(x,2,5)` (0)! Torch stays ON, hopper `(x,2,1)` stays LOCKED!
                //     - 42+ items in `(x,3,1)` = signal 3 -> `(x,3,3)` (3), `(x,3,4)` (2), `(x,2,5)` (1) -> powers `(x,1,5)` -> repeater `(x,1,4)` turns ON -> powers `(x,1,3)` -> wall torch `(x,1,2)` turns OFF -> `(x,2,2)` unpowers -> hopper `(x,2,1)` UNLOCKS and drains 1 item into chest `(x,1,1)` until back to 41!
                //     - Overflow-proof! Every slice is completely independent (`signal 3` never bleeds to neighbor slice beyond 1)!
                t.blocks.clear();
            }
            t = new TemplateDef("tpl_auto_sorter", "4组全自动漏斗物品分类机", "4-Slice Auto Item Sorter",
                    "红石自动化", "向右侧箱子放入铁锭/金锭/钻石/绿宝石即可自动分类", 0x2196F3, 6, 5, 6);
            for (int x = 0; x < 6; x++) {
                for (int z = 0; z < 6; z++) addBlock(t, x, 0, z, "smooth_stone");
            }
            addBlock(t, 5, 3, 1, "smooth_stone");
            addBlock(t, 5, 4, 1, "chest[facing=north]");
            addBlock(t, 0, 3, 1, "smooth_stone");
            addBlock(t, 0, 4, 1, "chest[facing=north]");
            for (int x = 1; x <= 4; x++) {
                addBlock(t, x, 1, 1, "chest[facing=north]");
                addBlock(t, x, 2, 1, "hopper[facing=down]");
                addBlock(t, x, 3, 1, "hopper[facing=south]", filterItems[x - 1], 41, 1);
                addBlock(t, x, 4, 1, "hopper[facing=west]");

                addBlock(t, x, 1, 3, "smooth_stone");
                addBlock(t, x, 1, 2, "redstone_wall_torch[facing=north]");
                addBlock(t, x, 1, 4, "repeater[facing=south,delay=1]");
                addBlock(t, x, 1, 5, "smooth_stone");
                addBlock(t, x, 2, 5, "redstone_wire");

                addBlock(t, x, 2, 2, "smooth_stone");
                addBlock(t, x, 3, 2, "comparator[facing=north]");
                addBlock(t, x, 2, 3, "smooth_stone");
                addBlock(t, x, 3, 3, "redstone_wire");
                addBlock(t, x, 2, 4, "smooth_stone");
                addBlock(t, x, 3, 4, "redstone_wire");
            }
            reg(t);
        }

        // 14. Observer Auto Sugarcane Farm (7x5x5)
        {
            TemplateDef t = new TemplateDef("tpl_auto_farm", "观察者全自动甘蔗农场", "Observer Auto Sugarcane Farm",
                    "红石自动化", "甘蔗长到3格高时自动收割并顺水流汇入前方收集箱", 0x66BB6A, 7, 5, 5);
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 5; z++) addBlock(t, x, 0, z, "smooth_stone");
            }
            // Front collection trench at z=1 (water flowing EAST->WEST into hopper at (1,1,1) -> chest at (0,1,1))
            addBlock(t, 0, 1, 1, "chest[facing=north]");
            addBlock(t, 1, 1, 1, "hopper[facing=west]");
            addBlock(t, 5, 1, 1, "water"); // flows x=5 -> x=2, wait: x=2..5! (1,1,1) is hopper!
            // Back irrigation water at z=3 (under pistons? Put water at z=3, y=1, sand at z=2, y=1, pistons at z=3, y=2!)
            addBlock(t, 1, 1, 3, "water");
            for (int x = 1; x <= 5; x++) {
                addBlock(t, x, 1, 2, "sand");
                addBlock(t, x, 2, 2, "sugar_cane");
                // Piston at (x,3,3) facing NORTH (toward sugarcane 2nd block at y=3!)
                addBlock(t, x, 2, 3, "smooth_stone");
                addBlock(t, x, 3, 3, "piston[facing=north]");
                // Observer at (x,4,3) facing NORTH (watching 3rd block of sugarcane at y=4!)
                addBlock(t, x, 4, 3, "observer[facing=north]");
                // Wire behind observers on (x,3,4) -> wait: observer outputs SOUTH to (x,4,4)! Put stone at (x,3,4) and wire at (x,4,4)?
                // Better: put solid stone at (x,3,4) and redstone_wire at (x,4,4)? Wait: (x,4,4) wire sits on (x,3,4) stone, which powers (x,3,3) pistons directly!
                addBlock(t, x, 2, 4, "smooth_stone");
                addBlock(t, x, 3, 4, "smooth_stone");
                addBlock(t, x, 4, 4, "redstone_wire");
            }
            // Glass enclosure front & sides
            for (int y = 1; y <= 4; y++) {
                addBlock(t, 0, y, 2, "glass");
                addBlock(t, 0, y, 3, "glass");
                addBlock(t, 6, y, 1, "glass");
                addBlock(t, 6, y, 2, "glass");
                addBlock(t, 6, y, 3, "glass");
                if (y >= 2) {
                    for (int x = 1; x <= 5; x++) addBlock(t, x, y, 0, "glass");
                }
            }
            addBlock(t, 0, 1, 0, "smooth_stone");
            for (int x = 1; x <= 6; x++) addBlock(t, x, 1, 0, "smooth_stone");
            reg(t);
        }

        // 15. Slime Block Flying Machine (3x5x8)
        {
            TemplateDef t = new TemplateDef("tpl_flying_machine", "粘液块活塞红石飞行器", "Slime Block Flying Machine",
                    "红石自动化", "按下后方发射按钮即可启动飞行器向前方高空持续飞行", 0x76FF03, 3, 5, 8);
            // Launch tower at z=6..7
            addBlock(t, 1, 0, 6, "obsidian");
            addBlock(t, 1, 1, 6, "obsidian");
            addBlock(t, 1, 2, 6, "obsidian");
            addBlock(t, 1, 0, 7, "obsidian");
            addBlock(t, 1, 1, 7, "obsidian");
            addBlock(t, 1, 2, 7, "obsidian");
            // Note block + button at (1,3,6) & (1,3,7) to trigger rear observer at (1,3,5)
            addBlock(t, 1, 3, 6, "note_block");
            addBlock(t, 1, 3, 7, "stone_button[face=wall,facing=south]"); //Wait: button on SOUTH side of (1,3,6) is at (1,3,7) facing=south? Let's put button on TOP of (1,3,6) at (1,4,6) -> powers note_block (1,3,6) directly!
            t.blocks.removeIf(bp -> bp.dx == 1 && bp.dy == 3 && bp.dz == 7);
            addBlock(t, 1, 4, 6, "stone_button[face=floor,facing=north]");

            // 1-way flying machine flying NORTH (-Z) at y=3..4, z=1..5:
            // Front unit (z=1..2)
            addBlock(t, 1, 3, 1, "observer[facing=north]");
            addBlock(t, 1, 3, 2, "sticky_piston[facing=south]");
            addBlock(t, 1, 4, 1, "slime_block");
            addBlock(t, 1, 4, 2, "slime_block");
            // Middle slime
            addBlock(t, 1, 3, 3, "slime_block");
            // Back unit (z=4..5)
            addBlock(t, 1, 3, 4, "piston[facing=north]");
            addBlock(t, 1, 3, 5, "observer[facing=south]");
            addBlock(t, 1, 4, 4, "slime_block");
            addBlock(t, 1, 4, 5, "slime_block");
            reg(t);
        }

        // 16. Multi-Speed Redstone Clock Hub (7x3x6)
        {
            TemplateDef t = new TemplateDef("tpl_redstone_clock", "多档位红石脉冲时钟发生器", "Multi-Speed Redstone Clock Hub",
                    "红石电路", "含超快比较器/中速中继器/慢速漏斗脉冲3组时钟与指示灯", 0xFFC107, 7, 3, 6);
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 6; z++) addBlock(t, x, 0, z, "smooth_stone");
            }
            // Clock 1 (x=0..1): Fast Comparator Clock
            addBlock(t, 0, 1, 0, "lever[face=floor,facing=north]");
            addBlock(t, 0, 1, 1, "comparator[facing=north,mode=subtract]");
            addBlock(t, 0, 1, 2, "redstone_wire");
            addBlock(t, 1, 1, 2, "redstone_wire");
            addBlock(t, 1, 1, 1, "redstone_wire");
            addBlock(t, 0, 1, 3, "redstone_wire");
            addBlock(t, 0, 1, 4, "redstone_lamp");

            // Clock 2 (x=2..4): 4-Repeater Medium Clock
            addBlock(t, 3, 1, 0, "stone_button[face=floor,facing=north]");
            addBlock(t, 3, 1, 1, "redstone_wire");
            addBlock(t, 2, 1, 1, "repeater[facing=east,delay=4]");
            addBlock(t, 2, 1, 2, "redstone_wire");
            addBlock(t, 2, 1, 3, "repeater[facing=north,delay=4]");
            addBlock(t, 2, 1, 4, "redstone_wire");
            addBlock(t, 3, 1, 4, "repeater[facing=west,delay=4]");
            addBlock(t, 4, 1, 4, "redstone_wire");
            addBlock(t, 4, 1, 3, "repeater[facing=south,delay=4]");
            addBlock(t, 4, 1, 2, "redstone_wire");
            addBlock(t, 3, 1, 2, "redstone_wire");
            addBlock(t, 3, 1, 5, "redstone_lamp");

            // Clock 3 (x=5..6): Hopper-Hopper Slow Clock
            addBlock(t, 5, 1, 2, "hopper[facing=east]", "redstone", 8, 1);
            addBlock(t, 6, 1, 2, "hopper[facing=west]");
            addBlock(t, 5, 1, 3, "comparator[facing=north]");
            addBlock(t, 5, 1, 4, "redstone_lamp");
            addBlock(t, 6, 1, 3, "lever[face=floor,facing=north]"); // locks hopper (6,1,2) to pause!
            reg(t);
        }

        // 17. T-Flip-Flop & Logic Gates Lab (7x3x5)
        {
            TemplateDef t = new TemplateDef("tpl_t_flip_flop", "T触发器与逻辑门实验台", "T-Flip-Flop & Logic Gates Lab",
                    "红石电路", "左侧按钮控制T触发器永久开关，右侧演示与门/异或门逻辑", 0x9C27B0, 7, 3, 5);
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 5; z++) addBlock(t, x, 0, z, "smooth_stone");
            }
            // Module 1 (x=0..2): Dropper-Hopper T-Flip-Flop (button toggles lamp permanently!)
            addBlock(t, 1, 1, 0, "stone_button[face=floor,facing=north]");
            addBlock(t, 1, 1, 1, "dropper[facing=south]", "iron_ingot", 1, 1);
            addBlock(t, 1, 1, 2, "hopper[facing=north]"); // points back into dropper, Wait: dropper[facing=south] feeds hopper(1,1,2), hopper needs to wait? No, classic 2-dropper + 1-hopper T-flip-flop:
            // Dropper A (1,1,1) [facing=up] -> Dropper B (1,2,1) [facing=south] -> Hopper C (1,2,2) [facing=down] -> Hopper D (1,1,2) [facing=north]!
            // When button on Dropper A is pressed, A & B pulse -> item cycles A->B->C->D->A, wait: simpler 1-dropper + 1-hopper? No:
            // Classic 4-block T-Flip-Flop: Dropper(1,1,1)[facing=up], Dropper(1,2,1)[facing=south], Hopper(1,2,2)[facing=down], Hopper(1,1,2)[facing=north]:
            // Put comparator[facing=north] at (1,1,3) reading Hopper(1,1,2) -> lamp at (1,1,4)!
            // Wait: if Dropper(1,1,1) has 1 item and button is at (1,1,0) on stone(1,1,0):
            // Let's trace: button at (1,2,0) on stone(1,1,0) powers Dropper A(1,1,1) AND Dropper B(1,2,1)? No, button on (1,1,0) powers (1,1,1), which pushes item UP into Dropper B(1,2,1)!
            // Wait: to alternate between A and B:
            // Dropper A(1,1,1)[facing=up] -> Dropper B(1,2,1)[facing=south] -> Hopper C(1,2,2)[facing=down] -> Hopper D(1,1,2)[facing=north]:
            // Wait: when (1,1,0) stone with button at (1,2,0)? No, put button on (1,1,0) [face=wall,facing=north] attached to Dropper? No, (1,1,0) button[face=floor] -> (1,1,1) dropper A! When A fires, item goes to B; does B fire at the same time? If button is at (1,2,0) attached to B(1,2,1)? Then BOTH A and B fire on the same tick! If item is in A: A fires -> moves to B (which already fired empty!), item stays in B? No, B is facing south into C(hopper), C immediately pulls into D -> A! Wait: if Hopper D is at (1,1,2) facing NORTH into A, and C is NOT used, just **Dropper A(1,1,1)[facing=south]** + **Hopper B(1,1,2)[facing=north]** + **torch locking Hopper B**?
            // Wait: even simpler, 100% foolproof **Sticky-Piston Block-Swap T-Flip-Flop**!
            // Button -> Repeater? No, 1-tick sticky piston spits out a `redstone_block`!
            // Actually, in Java Edition, a `sticky_piston` pulsed for **1 redstone tick (2 game ticks)** spits out and leaves behind a `redstone_block`!
            // How to generate a 1-tick pulse from a button? An **`observer`** watching a `note_block` (with `stone_button` on top)!
            // Look how tiny & 100% reliable in Java 1.20:
            // (1,1,0) `stone_button[face=floor]` -> (1,1,1) `note_block` -> (1,1,2) `observer[facing=north]` (outputs 1-tick pulse SOUTH into (1,1,3)!) -> (1,1,3) `sticky_piston[facing=south]` -> (1,1,4) `redstone_block` -> next to (1,1,5)? Wait: `l=5`, so use `z=0..4`:
            // (1,1,0) `note_block` (button at (1,2,0)), (1,1,1) `observer[facing=north]`, (1,1,2) `sticky_piston[facing=south]`, (1,1,3) `redstone_block`, (1,1,4) `air`? Put lamp at (1,1,4)? No, when piston spits redstone_block to (1,1,4), it lights lamp at (1,2,4) or (2,1,4)!
            // Put `redstone_lamp` at (2,1,4) and (0,1,4)! Press button once -> redstone_block pushes to (1,1,4) (LAMPS ON!). Press again -> piston pulls redstone_block back to (1,1,3) (LAMPS OFF!).
            t.blocks.clear();
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 5; z++) addBlock(t, x, 0, z, "smooth_stone");
            }
            addBlock(t, 1, 1, 0, "note_block");
            addBlock(t, 1, 2, 0, "stone_button[face=floor,facing=north]");
            addBlock(t, 1, 1, 1, "observer[facing=north]");
            addBlock(t, 1, 1, 2, "sticky_piston[facing=south]");
            addBlock(t, 1, 1, 3, "redstone_block");
            addBlock(t, 0, 1, 4, "redstone_lamp");
            addBlock(t, 2, 1, 4, "redstone_lamp");

            // Module 2 (x=4..6): AND Gate (2 levers -> both ON lights lamp at (5,1,4))
            addBlock(t, 4, 1, 0, "lever[face=floor,facing=north]");
            addBlock(t, 6, 1, 0, "lever[face=floor,facing=north]");
            addBlock(t, 4, 1, 1, "smooth_stone");
            addBlock(t, 6, 1, 1, "smooth_stone");
            addBlock(t, 4, 2, 1, "redstone_torch");
            addBlock(t, 6, 2, 1, "redstone_torch");
            addBlock(t, 5, 1, 1, "smooth_stone");
            addBlock(t, 5, 2, 1, "redstone_wire"); // stays ON unless BOTH levers are ON!
            addBlock(t, 5, 1, 2, "redstone_wall_torch[facing=south]"); // attached to (5,1,1)! Turns ON only when BOTH levers are ON!
            addBlock(t, 5, 1, 3, "redstone_wire");
            addBlock(t, 5, 1, 4, "redstone_lamp");
            reg(t);
        }

        // 18. 4-Bit Redstone Combination Lock Vault (9x4x6)
        {
            TemplateDef t = new TemplateDef("tpl_combination_lock", "4位可调红石密码锁铁门", "4-Bit Combination Lock Vault",
                    "红石电路", "密码为 1-0-1-1（拨动第1、3、4号拉杆向下）即可解锁铁门", 0x607D8B, 9, 4, 6);
            for (int x = 0; x < 9; x++) {
                for (int z = 0; z < 6; z++) addBlock(t, x, 0, z, "smooth_stone");
            }
            // Front wall at z=1 (x=0..8, y=1..3), levers at (1,2,0),(3,2,0),(5,2,0),(7,2,0) on wall (z=1)
            for (int x = 0; x < 9; x++) {
                for (int y = 1; y <= 3; y++) {
                    addBlock(t, x, y, 1, "chiseled_stone_bricks");
                }
            }
            // Code = 1-0-1-1:
            // Bit 1 (x=1): target ON -> torch on BACK of (1,2,1) at (1,2,2) turns OFF when lever is ON!
            // Bit 2 (x=3): target OFF -> wire on (3,2,2) stays OFF when lever is OFF! (No torch!)
            // Bit 3 (x=5): target ON -> torch at (5,2,2) turns OFF when lever is ON!
            // Bit 4 (x=7): target ON -> torch at (7,2,2) turns OFF when lever is ON!
            int[] lx = {1, 3, 5, 7};
            boolean[] code = {true, false, true, true};
            for (int i = 0; i < 4; i++) {
                int x = lx[i];
                addBlock(t, x, 2, 0, "lever[face=wall,facing=north]");
                if (code[i]) {
                    addBlock(t, x, 2, 2, "redstone_wall_torch[facing=south]"); // attached to (x,2,1)!
                } else {
                    addBlock(t, x, 1, 2, "smooth_stone");
                    addBlock(t, x, 2, 2, "redstone_wire");
                }
                // Connect bus at z=3 (y=1)
                addBlock(t, x, 1, 2, "smooth_stone"); // wait: if code[i]==true, torch is at y=2, z=2, powers wire at (x,1,3) via (x,1,2) wire? Put wire at (x,1,3)!
            }
            // Re-do bus cleanly:
            // For each bit x in {1,3,5,7}:
            // - if code==true: torch at (x,2,2) [wall_torch facing=south] -> powers (x,1,2) air? No, torch at y=2 does NOT power wire at y=1!
            //   Put wire at (x,2,3) on block (x,1,3) -> torch at (x,2,2) powers adjacent wire (x,2,3) directly!!
            // - if code==false: wire at (x,2,2) on block (x,1,2) -> connects directly to wire at (x,2,3)!!
            t.blocks.removeIf(bp -> bp.dz >= 2);
            for (int i = 0; i < 4; i++) {
                int x = lx[i];
                if (code[i]) {
                    addBlock(t, x, 2, 2, "redstone_wall_torch[facing=south]");
                } else {
                    addBlock(t, x, 1, 2, "smooth_stone");
                    addBlock(t, x, 2, 2, "redstone_wire");
                }
            }
            // Shared NOR bus along x=1..8 at y=2, z=3 (on stone blocks at y=1, z=3):
            for (int x = 1; x <= 8; x++) {
                addBlock(t, x, 1, 3, "smooth_stone");
                addBlock(t, x, 2, 3, "redstone_wire");
            }
            // When all 4 bits match 1-0-1-1, the entire bus (1..8, 2, 3) is OFF!
            // Inverter at (8,2,4): stone at (8,2,4) with wire at (8,2,3) pointing? No, put repeater[facing=north] at (8,2,4)? No, wire at (8,2,3) runs into (8,2,4)? Wire running along X does not point SOUTH into (8,2,4) unless (8,2,4) is wire or repeater!
            // Put repeater[facing=north] at (8,2,4) (inputs from NORTH z=3, outputs SOUTH into (8,2,5) stone!), wait: put stone at (8,2,5) and torch at (8,1,5) or (7,2,5)!
            addBlock(t, 8, 1, 4, "smooth_stone");
            addBlock(t, 8, 2, 4, "repeater[facing=north,delay=1]");
            addBlock(t, 8, 2, 5, "smooth_stone");
            addBlock(t, 8, 1, 5, "smooth_stone");
            addBlock(t, 8, 3, 5, "redstone_torch"); // ON only when code is correct!
            // Lamp + Iron Door at x=8, z=1? Put Iron Door at (8,1,1) (remove stone at (8,1..2,1) and replace with iron_door)!
            t.blocks.removeIf(bp -> bp.dx == 8 && bp.dz == 1 && (bp.dy == 1 || bp.dy == 2));
            addBlock(t, 8, 1, 1, "iron_door[facing=north,half=lower]");
            addBlock(t, 8, 2, 1, "iron_door[facing=north,half=upper]");
            addBlock(t, 8, 3, 1, "redstone_lamp");
            // Connect torch at (8,3,5) forward to (8,3,1) lamp & door:
            for (int z = 2; z <= 4; z++) {
                addBlock(t, 8, 2, z, (z == 4) ? "repeater[facing=north,delay=1]" : "smooth_stone");
            }
            // Wait: (8,2,4) already had repeater! Put wire from (8,3,5) torch? No, torch on TOP of (8,2,5) is at (8,3,5); put wire at (7,3,5)?
            // Even cleaner: put torch on WEST side of (8,2,5) at (7,2,5) [wall_torch facing=east? No, facing=west!] -> wire on (7,1,4) -> (7,1,2) -> (8,1,2) -> opens door (8,1,1)!
            t.blocks.removeIf(bp -> bp.dx == 8 && bp.dy == 3 && bp.dz == 5);
            t.blocks.removeIf(bp -> bp.dx == 8 && bp.dy == 2 && bp.dz >= 2 && bp.dz <= 3);
            addBlock(t, 7, 2, 5, "redstone_wall_torch[facing=west]");
            addBlock(t, 7, 1, 4, "smooth_stone");
            addBlock(t, 7, 2, 4, "redstone_wire");
            // Wait: (7,2,4) wire is right next to (7,1,3) stone / (7,2,3) bus wire! That would short-circuit!
            // Route on y=3 instead (`(7,3,4)`?): put stone at (8,2,5), torch on TOP at (8,3,5), stone at (8,3,4)? No, torch at (8,3,5) powers (8,4,5)? Put redstone_wall_torch[facing=south] on (8,3,4)? No:
            // Put stone at (8,2,5), redstone_wall_torch[facing=north] at (8,2,4)? No, (8,2,4) has repeater!
            // Put repeater at (8,2,4) [facing=north] -> outputs into (8,2,5) [stone] -> torch at (8,3,5) -> block above torch (8,4,5)? No, torch at (8,3,5) powers (8,3,6)? Keep inside z=0..5:
            // Put repeater[facing=north] at (8,1,4) (on y=0)! Wait: at (8,2,3) is bus wire on (8,1,3) stone! Put wire at (8,2,4) on (8,1,4) stone -> (8,2,5) stone -> torch on (8,3,5) -> block (8,4,5)?
            //Wait: if torch is at (8,3,5), it powers wire directly adjacent at (8,3,4)! Put glass/stone at (8,2,4)? No, (8,2,4) is wire! So put wire at (7,3,5) on (7,2,5) stone -> (7,3,4) on (7,2,4) stone -> ... -> (8,3,2) -> lamp (8,3,1) & wire down to door!
            // Let's keep it super clean at z=0..5:
            // Bus at y=2, z=3 (x=1..7), turn SOUTH at x=7? No, x=7 has bit4! So extend bus to x=8 (`(8,2,3)`), step down to `(8,1,4)` wire -> `(8,1,5)` `smooth_stone` -> `(8,2,5)` `redstone_torch`? No, wire at `(8,1,4)` powers `(8,1,5)` ONLY if it points into it (it does, from z=4->z=5!).
            // Wait: if `(8,2,5)` is `redstone_torch`, then `(8,3,5)` is `smooth_stone` -> powers `(8,3,4)` `redstone_wire` (on `(8,2,4)` `smooth_stone`) -> `(8,3,3)` (on `(8,2,3)`? No, `(8,2,3)` is bus wire!).
            // Put `(8,3,4)` wire on `(8,2,4)`, `(8,3,3)` wire on `(8,2,3)`? No, move bus to x=1..7 (`(7,2,3)`), turn at `(7,2,4)`? Wait: `(7,2,3)` IS bit4's output, so bus ends at `(7,2,3)`, goes `(7,2,4)`? No, `(7,2,4)` is right behind `(7,2,3)`.
            // Just make `t` height=5 (`y=0..4`), put `(8,2,4)`=wire on `(8,1,4)`=stone, `(8,1,5)`=stone, `(8,2,5)`=torch? No, `(8,2,3)` is bus wire -> `(8,1,4)` is 1 lower -> `(8,1,5)`=stone -> `(8,2,5)`=torch -> `(8,3,5)`=stone -> `(8,3,4)`=wire on `(8,2,4)`? No, `(8,2,4)` has wire! Put `(8,3,4)` wire on `(8,2,4)`? Can't have wire at y=2 AND y=3 at same (8,4)!
            // Solution: route return line at `x=8` on `y=3`, and keep bus at `x=1..7, y=2, z=3` -> `(8,2,3)` = `repeater[facing=west]` (reads `(7,2,3)`, outputs EAST? No, `x=8` is EAST of `x=7`, so `repeater[facing=west]` reads `x=7` and outputs into `(9,2,3)`? Wait: if `(8,2,3)` is `repeater[facing=west]`, it outputs into `(8,2,3)`'s EAST side = `x=9`!).
            // Make width = 10 (`x=0..9`): door at `x=9`!
            t = new TemplateDef("tpl_combination_lock", "4位可调红石密码锁铁门", "4-Bit Combination Lock Vault",
                    "红石电路", "密码为 1-0-1-1（拨动第1、3、4号拉杆向下）即可开启铁门", 0x607D8B, 10, 5, 6);
            for (int x = 0; x < 10; x++) {
                for (int z = 0; z < 6; z++) addBlock(t, x, 0, z, "smooth_stone");
            }
            for (int x = 0; x < 10; x++) {
                for (int y = 1; y <= 3; y++) {
                    if (x == 9 && (y == 1 || y == 2)) continue;
                    addBlock(t, x, y, 1, "chiseled_stone_bricks");
                }
            }
            addBlock(t, 9, 1, 1, "iron_door[facing=north,half=lower]");
            addBlock(t, 9, 2, 1, "iron_door[facing=north,half=upper]");
            addBlock(t, 9, 3, 1, "redstone_lamp");
            for (int i = 0; i < 4; i++) {
                int x = lx[i];
                addBlock(t, x, 2, 0, "lever[face=wall,facing=north]");
                if (code[i]) {
                    addBlock(t, x, 2, 2, "redstone_wall_torch[facing=south]");
                } else {
                    addBlock(t, x, 1, 2, "smooth_stone");
                    addBlock(t, x, 2, 2, "redstone_wire");
                }
            }
            for (int x = 1; x <= 7; x++) {
                addBlock(t, x, 1, 3, "smooth_stone");
                addBlock(t, x, 2, 3, "redstone_wire");
            }
            // Bus at (7,2,3) -> repeater[facing=west] at (8,2,3) on stone(8,1,3) -> powers (9,2,3) stone!
            addBlock(t, 8, 1, 3, "smooth_stone");
            addBlock(t, 8, 2, 3, "repeater[facing=west,delay=1]");
            addBlock(t, 9, 1, 3, "smooth_stone");
            addBlock(t, 9, 2, 3, "smooth_stone");
            // Wall torch on NORTH side of (9,2,3) at (9,2,2)!!
            // Wait: (9,2,2) IS directly behind upper half of iron_door (9,2,1) AND directly below (9,3,2)!
            // When bus is OFF (code 1-0-1-1!), (9,2,3) is OFF -> torch at (9,2,2) is ON -> opens iron_door (9,1..2,1) AND lights lamp (9,3,1)? Put wire/block at (9,3,2) -> powers lamp (9,3,1)!
            addBlock(t, 9, 2, 2, "redstone_wall_torch[facing=north]");
            addBlock(t, 9, 3, 2, "smooth_stone");
            // Wait: torch at (9,2,2) strongly powers (9,3,2) above it, which powers lamp at (9,3,1)! AND torch at (9,2,2) is directly behind iron_door (9,2,1), so iron_door opens immediately!
            reg(t);
        }
    }
}
