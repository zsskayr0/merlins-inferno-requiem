package dev.zsskayr.merlins_inferno.client.grimmorium.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * The Trail, the first page of the Teachings: for each Circle, the milestones that lead out of it, in order, down a
 * spine drawn in pen. Read from {@code assets/<namespace>/grimmorium/trail.json}. A milestone's words are
 * {@code grimmorium.trail.<id>} and {@code grimmorium.trail.<id>.hint}; it is done when its requirement is met, and it
 * opens the page it names, if that page is written.
 */
public record Trail(List<Circle> circles) {
    public static final Trail NONE = new Trail(List.of());

    public record Circle(int circle, List<Milestone> milestones) {}

    public record Milestone(String id, ResourceLocation icon, Requirement done, ResourceLocation opens) {
        public String titleKey() { return "grimmorium.trail." + id; }

        public String hintKey() { return titleKey() + ".hint"; }
    }

    public static Trail read(String namespace, JsonObject json) {
        String path = "grimmorium/trail.json";
        List<Circle> circles = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement c : json.getAsJsonArray("circles")) {
            JsonObject circle = c.getAsJsonObject();
            int n = circle.get("circle").getAsInt();
            if (n < 1 || n > 3) throw new IllegalArgumentException(path + ": a Circle is 1 to 3");
            if (circles.stream().anyMatch(o -> o.circle() == n)) throw new IllegalArgumentException(path + ": Circle " + n + " twice");
            List<Milestone> milestones = new ArrayList<>();
            for (JsonElement m : circle.getAsJsonArray("milestones")) {
                JsonObject o = m.getAsJsonObject();
                String id = o.get("id").getAsString();
                if (!id.matches("[a-z0-9_]+")) throw new IllegalArgumentException(path + ": milestone id '" + id + "'");
                if (!ids.add(id)) throw new IllegalArgumentException(path + ": milestone '" + id + "' twice");
                ResourceLocation icon = ResourceLocation.tryParse(o.get("icon").getAsString());
                if (icon == null) throw new IllegalArgumentException(path + ": bad icon of '" + id + "'");
                Requirement done = Requirement.read(o.getAsJsonObject("done"), path + " (" + id + ")");
                ResourceLocation opens = o.has("opens") ? EntryFormat.link(o.get("opens").getAsString(), namespace, "trail") : null;
                milestones.add(new Milestone(id, icon, done, opens));
            }
            circles.add(new Circle(n, List.copyOf(milestones)));
        }
        circles.sort(java.util.Comparator.comparingInt(Circle::circle));
        return new Trail(List.copyOf(circles));
    }

    /** Where the reader stands on a Circle's line: the first milestone not yet done, or the count when all are. */
    public static int reached(List<Boolean> done) {
        for (int i = 0; i < done.size(); i++) if (!done.get(i)) return i;
        return done.size();
    }
}
