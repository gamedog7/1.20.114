public class VerifyRedstone {
    public static void main(String[] args) throws Exception {
        aa.a();
        acs.a();
        String ver = aa.b().c();
        if (!"1.20.114红石模板更新".equals(ver)) {
            throw new AssertionError("Unexpected version: " + ver);
        }

        int tplCount = RedstoneTemplateRegistry.TEMPLATE_ITEMS.size();
        if (tplCount < 16) {
            throw new AssertionError("Expected >= 16 redstone templates, got " + tplCount);
        }

        // Validate every single block state spec and rotation in every template against bootstrapped registry
        int totalBlocks = 0;
        for (RedstoneTemplates.TemplateDef def : RedstoneTemplates.getAll().values()) {
            if (def.blocks.isEmpty()) {
                throw new AssertionError("Empty template: " + def.id);
            }
            for (RedstoneTemplates.BlockPlacement bp : def.blocks) {
                if (bp.dx < 0 || bp.dx >= def.width || bp.dy < 0 || bp.dy >= def.height || bp.dz < 0 || bp.dz >= def.length) {
                    throw new AssertionError("Out-of-bounds block in " + def.id + ": (" + bp.dx + "," + bp.dy + "," + bp.dz + ")");
                }
                dcb state = RedstoneTemplateItem.parseState(bp.blockSpec);
                if (state == null || state.b() == cpo.a) {
                    throw new AssertionError("Invalid blockSpec in " + def.id + ": " + bp.blockSpec);
                }
                // Check every k=v property actually parsed cleanly
                int br = bp.blockSpec.indexOf('[');
                if (br >= 0) {
                    int end = bp.blockSpec.lastIndexOf(']');
                    String props = bp.blockSpec.substring(br + 1, end);
                    dcc<cpn, dcb> defState = state.b().l();
                    for (String kv : props.split(",")) {
                        String[] parts = kv.split("=");
                        dde<?> prop = defState.a(parts[0].trim());
                        if (prop == null) {
                            throw new AssertionError("Unknown property " + parts[0] + " on " + bp.blockSpec + " in " + def.id);
                        }
                        if (prop.b(parts[1].trim()).isEmpty()) {
                            throw new AssertionError("Invalid property value " + kv + " on " + bp.blockSpec + " in " + def.id);
                        }
                    }
                }
                // Verify rotation doesn't throw
                state.a(cvz.b);
                state.a(cvz.c);
                state.a(cvz.d);
                if (bp.containerItem != null) {
                    cfu item = jb.i.a(new acq("minecraft", bp.containerItem));
                    if (item == null || item == cgc.a) {
                        throw new AssertionError("Invalid containerItem in " + def.id + ": " + bp.containerItem);
                    }
                }
                totalBlocks++;
            }
            if (!RedstoneTemplateRegistry.TEMPLATE_ITEMS.containsKey(def.id)) {
                throw new AssertionError("Template not registered as item: " + def.id);
            }
        }

        // Verify previous versions' contents remain intact
        if (AirDefenseBlocks.BLOCKS.size() != 3 || AirDefenseRegistry.LAUNCHERS.size() != 9) {
            throw new AssertionError("Existing 1.20.113 AA content broken!");
        }
        if (MetroBlocks.BLOCKS.size() != 6 || TransportRegistry.ITEMS.size() != 15) {
            throw new AssertionError("Existing 1.20.112 transport content broken!");
        }
        if (GunRegistry.ALL_GUNS.isEmpty()) {
            throw new AssertionError("Existing 1.20.111 gun content broken!");
        }

        Class.forName("ceg");
        Class.forName("cgc");
        Class.forName("RedstoneTemplateItem");
        Class.forName("RedstoneTemplates");
        Class.forName("RedstoneTemplateRegistry");

        System.out.println("VERIFY_OK: version=" + ver
                + ", redstone_templates=" + tplCount
                + ", total_template_blocks=" + totalBlocks
                + ", aa_blocks=" + AirDefenseBlocks.BLOCKS.size()
                + ", launchers=" + AirDefenseRegistry.LAUNCHERS.size()
                + ", transport_vehicles=" + TransportRegistry.ITEMS.size()
                + ", guns=" + GunRegistry.ALL_GUNS.size());
    }
}
