package stubbies;
import java.util.*;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.entity.custom.CustomEntityDefinition;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.event.java.ServerSpawnEntityEvent;
import org.geysermc.geyser.api.event.lifecycle.*;
import org.geysermc.geyser.api.extension.Extension;
import org.geysermc.geyser.api.util.Identifier;

/** Shows Bedrock players each stubby creeper's own body, and lets the plugin tell it how close he is to the bang. */
public class StubbiesExtension implements Extension {
    private static final String[] LOOKS = looks(); private final Map<String, CustomEntityDefinition> bodies = new HashMap<>();
    private static String[] looks() { try (var in = StubbiesExtension.class.getResourceAsStream("/looks.txt")) { return new String(in.readAllBytes()).trim().split("\\s+"); } catch (java.io.IOException e) { throw new IllegalStateException(e); } }
    @Subscribe public void onDefine(GeyserDefineEntitiesEvent e) { for (String k : LOOKS) { var d = CustomEntityDefinition.of(Identifier.of("stubbies:" + k)); bodies.put(k, d); e.register(d); } logger().info("stubby bodies registered"); }
    @Subscribe public void onProperties(GeyserDefineEntityPropertiesEvent e) {
        for (String k : LOOKS) System.getProperties().put("stubbies." + k + ".swell", e.registerIntegerProperty(Identifier.of("stubbies:" + k), Identifier.of("stubby:swell"), 0, 10, 0));
        logger().info("stubby properties registered");
    }
    @Subscribe public void onSpawn(ServerSpawnEntityEvent e) {
        if (System.getProperties().get("stubbies.ids") instanceof Map<?, ?> ids && ids.get(e.uuid()) instanceof String k && bodies.get(k) != null) {
            e.definition(bodies.get(k)); e.preSpawnConsumer(z -> { z.override(GeyserEntityDataTypes.SCALE, 1f); z.override(GeyserEntityDataTypes.HEIGHT, 1.275f); z.override(GeyserEntityDataTypes.WIDTH, .5f); });
        }
    }
}
