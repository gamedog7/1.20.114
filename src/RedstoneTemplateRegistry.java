import java.util.LinkedHashMap;
import java.util.Map;

public class RedstoneTemplateRegistry {
    public static final Map<String, RedstoneTemplateItem> TEMPLATE_ITEMS = new LinkedHashMap<>();
    private static boolean registered = false;

    public static void registerItems() {
        if (registered) return;
        registered = true;

        for (RedstoneTemplates.TemplateDef def : RedstoneTemplates.getAll().values()) {
            RedstoneTemplateItem item = hr.a(jb.i, def.id,
                    new RedstoneTemplateItem(def.id, def, new cfu.a().a(1).a(cgq.c)));
            TEMPLATE_ITEMS.put(def.id, item);
        }
    }

    public static void addToFunctionalTab(cef.e output) {
        for (RedstoneTemplateItem item : TEMPLATE_ITEMS.values()) {
            output.a(item);
        }
    }
}
