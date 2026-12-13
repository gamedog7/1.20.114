import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class RedstoneTemplateItem extends cfu {
    private final String key;
    private final RedstoneTemplates.TemplateDef template;
    private static final Map<String, dcb> STATE_CACHE = new HashMap<>();

    public RedstoneTemplateItem(String key, RedstoneTemplates.TemplateDef template, cfu.a props) {
        super(props);
        this.key = key;
        this.template = template;
    }

    public RedstoneTemplates.TemplateDef getTemplate() {
        return template;
    }

    @Override
    public bdx a(cij ctx) {
        cmm level = ctx.q();
        if (level.r_()) {
            return bdx.a;
        }

        byo player = ctx.o();
        ha facing = ctx.g(); // Player horizontal facing (NORTH, SOUTH, WEST, EAST)
        gu basePos = ctx.a().a(ctx.k()).a(facing, 2);

        if (player != null && player.bW()) {
            // Shift + RightClick: Preview bounding box with particles
            if (level instanceof aif sl) {
                spawnBoundingPreview(sl, basePos, facing);
            }
            level.a(null, basePos.u() + 0.5, basePos.v() + 0.5, basePos.w() + 0.5, amh.by, ami.e, 0.8f, 1.4f);
            player.a(sw.b(String.format("§b[预览: %s] §7尺寸 §e%d×%d×%d §f| §a%s",
                    template.cnName, template.width, template.height, template.length, template.usageHint)), true);
            return bdx.b;
        }

        cvz rot = rotationForFacing(facing);

        // Pass 1: solid/structural blocks
        for (RedstoneTemplates.BlockPlacement bp : template.blocks) {
            if (bp.secondPass) continue;
            placeSingle(level, basePos, bp, rot);
        }
        // Pass 2: dependent redstone components (wires, repeaters, torches, buttons, levers, TNT, doors)
        for (RedstoneTemplates.BlockPlacement bp : template.blocks) {
            if (!bp.secondPass) continue;
            placeSingle(level, basePos, bp, rot);
        }
        // Pass 3: populate dispensers/droppers/hoppers
        for (RedstoneTemplates.BlockPlacement bp : template.blocks) {
            if (bp.containerItem == null) continue;
            gu worldPos = toWorldPos(basePos, bp.dx, bp.dy, bp.dz, template.width, rot);
            czn be = level.c_(worldPos);
            if (be instanceof bdq container) {
                cfu item = jb.i.a(new acq("minecraft", bp.containerItem));
                if (item != null) {
                    int maxSlots = Math.min(bp.containerSlots, container.b());
                    for (int s = 0; s < maxSlots; s++) {
                        container.a(s, new cfz(item, bp.containerCount));
                    }
                    be.e();
                }
            }
        }

        level.a(null, basePos.u() + 0.5, basePos.v() + 0.5, basePos.w() + 0.5, amh.bv, ami.e, 1.1f, 1.15f);
        if (level instanceof aif sl) {
            spawnBoundingPreview(sl, basePos, facing);
        }

        if (player != null) {
            player.a(sw.b(String.format("§a[红石模板] §f已生成 §e%s §7(%d×%d×%d) §f| §b%s",
                    template.cnName, template.width, template.height, template.length, template.usageHint)), true);
            if (!player.fO().d) {
                ctx.n().h(1);
            }
        }
        return bdx.b;
    }

    private void placeSingle(cmm level, gu basePos, RedstoneTemplates.BlockPlacement bp, cvz rot) {
        dcb state = parseState(bp.blockSpec);
        if (state == null) return;
        dcb rotated = state.a(rot);
        gu worldPos = toWorldPos(basePos, bp.dx, bp.dy, bp.dz, template.width, rot);
        level.a(worldPos, rotated, 3);
    }

    private void spawnBoundingPreview(aif sl, gu basePos, ha facing) {
        cvz rot = rotationForFacing(facing);
        int w = template.width;
        int h = Math.min(template.height, 12);
        int l = template.length;
        int[] xs = {0, Math.max(0, w - 1)};
        int[] ys = {0, Math.max(0, h - 1)};
        int[] zs = {0, Math.max(0, l - 1)};
        for (int lx : xs) {
            for (int ly : ys) {
                for (int lz : zs) {
                    gu p = toWorldPos(basePos, lx, ly, lz, w, rot);
                    sl.a(iv.C, p.u() + 0.5, p.v() + 0.5, p.w() + 0.5, 4, 0.12, 0.12, 0.12, 0.01);
                }
            }
        }
        // Center indicator
        gu center = toWorldPos(basePos, w / 2, 1, l / 2, w, rot);
        sl.a(iv.w, center.u() + 0.5, center.v() + 0.5, center.w() + 0.5, 6, 0.4, 0.4, 0.4, 0.02);
    }

    public static cvz rotationForFacing(ha facing) {
        if (facing == ha.f) return cvz.b; // EAST -> CLOCKWISE_90
        if (facing == ha.d) return cvz.c; // SOUTH -> CLOCKWISE_180
        if (facing == ha.e) return cvz.d; // WEST -> COUNTERCLOCKWISE_90
        return cvz.a; // NORTH -> NONE
    }

    public static gu toWorldPos(gu origin, int lx, int ly, int lz, int width, cvz rot) {
        // Canonical coordinates: +X right, +Y up, -Z forward (NORTH)
        int dx = lx - (width / 2);
        int dz = -lz;
        int wx;
        int wz;
        if (rot == cvz.b) { // CLOCKWISE_90: (x, z) -> (-z, x)
            wx = -dz;
            wz = dx;
        } else if (rot == cvz.c) { // CLOCKWISE_180: (x, z) -> (-x, -z)
            wx = -dx;
            wz = -dz;
        } else if (rot == cvz.d) { // COUNTERCLOCKWISE_90: (x, z) -> (z, -x)
            wx = dz;
            wz = -dx;
        } else {
            wx = dx;
            wz = dz;
        }
        return origin.b(wx, ly, wz);
    }

    public static dcb parseState(String spec) {
        dcb cached = STATE_CACHE.get(spec);
        if (cached != null) return cached;

        String blockName = spec;
        String propsPart = null;
        int br = spec.indexOf('[');
        if (br >= 0) {
            blockName = spec.substring(0, br);
            int end = spec.lastIndexOf(']');
            if (end > br) {
                propsPart = spec.substring(br + 1, end);
            }
        }

        cpn block = jb.f.a(new acq("minecraft", blockName));
        if (block == null) return null;
        dcb state = block.n();
        if (propsPart != null && !propsPart.isEmpty()) {
            dcc<cpn, dcb> def = block.l();
            for (String kv : propsPart.split(",")) {
                int eq = kv.indexOf('=');
                if (eq <= 0) continue;
                String k = kv.substring(0, eq).trim();
                String v = kv.substring(eq + 1).trim();
                dde<?> prop = def.a(k);
                if (prop != null) {
                    state = setPropUnchecked(state, prop, v);
                }
            }
        }
        STATE_CACHE.put(spec, state);
        return state;
    }

    private static <T extends Comparable<T>> dcb setPropUnchecked(dcb state, dde<T> prop, String valStr) {
        Optional<T> parsed = prop.b(valStr);
        if (parsed.isPresent()) {
            return state.a(prop, parsed.get());
        }
        return state;
    }

    @Override
    public void a(cfz stack, cmm level, List<sw> tooltip, chq flag) {
        tooltip.add(sw.b("§6[" + template.category + "] §f" + template.cnName));
        tooltip.add(sw.b("§b尺寸: §f" + template.width + "×" + template.height + "×" + template.length
                + " §7| §e方块数: §f" + template.blocks.size()));
        tooltip.add(sw.b("§a用法: §f" + template.usageHint));
        tooltip.add(sw.b("§7右键地面一键生成 | Shift+右键粒子预览范围"));
    }
}
