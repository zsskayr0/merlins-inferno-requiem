package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeHabitat;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;

/**
 * Tamed Hydes having young. Nothing is fed or clicked for it: a grown male and female of the same owner, left at home
 * together (Stay or Wander), fed and out of any fight, pair up on their own. The female carries for the habitat's
 * gestation, gives birth at her side and rests for its birth interval. The cub is its mother's owner's from the first
 * tick, takes a coat from its parents under the same rule as the wild and knows both of them.
 *
 * <p>The times and the chance are the habitat's ({@code life} in {@code hyde_habitat}), shared with the dens. Close kin
 * do not pair: a parent with its young, or two with a parent in common.
 */
public final class HydeBreeding {
    private HydeBreeding() {}

    /** Blocks between two that pair up. */
    public static final int RANGE = 8;
    /** Ticks between two looks for a partner. */
    public static final int INTERVAL = 1200;

    /** One of a would-be pair, free of any entity. */
    public record Parent(UUID id, Sex sex, UUID owner, boolean grown, UUID mother, UUID father) {}

    /** A grown male and female of one owner that are not close kin. */
    public static boolean pair(Parent a, Parent b) {
        if (a.owner() == null || !a.owner().equals(b.owner()) || a.id().equals(b.id())) return false;
        return a.grown() && b.grown() && a.sex() != b.sex() && !related(a, b);
    }

    /** Parent and young, or two that share a known parent. */
    public static boolean related(Parent a, Parent b) {
        if (a.id().equals(b.mother()) || a.id().equals(b.father()) || b.id().equals(a.mother()) || b.id().equals(a.father()))
            return true;
        return a.mother() != null && a.mother().equals(b.mother()) || a.father() != null && a.father().equals(b.father());
    }

    public static Parent parent(HydeEntity hyde) {
        var kin = hyde.kin();
        return new Parent(hyde.getUUID(), kin.sex(hyde.getUUID()), hyde.getOwnerUUID(), !hyde.young(), kin.mother(), kin.father());
    }

    /** At home and at ease: left to stay or wander, fed, and twenty seconds clear of any fight. */
    public static boolean settled(HydeEntity hyde) {
        if (!hyde.owned() || !hyde.isAlive() || hyde.isVehicle() || hyde.isPassenger() || hyde.isNoAi()) return false;
        var order = hyde.activeOrder();
        if (order != HydeBehaviour.Order.STAY && order != HydeBehaviour.Order.WANDER) return false;
        return hyde.vitals().sated() && hyde.vitals().calm();
    }

    /** Every tick of a tamed Hyde, on the server. */
    public static void tick(HydeEntity hyde) {
        var kin = hyde.kin();
        if (kin.gestation() > 0) {
            if (kin.gestation() > 1) kin.gestation(kin.gestation() - 1);
            // Due. With no room at her side she holds on and tries again in a moment.
            else if (hyde.tickCount % 20 == 0 && birth(hyde)) {
                kin.gestation(0);
                kin.litter(null, "");
                kin.recovery(HydeHabitat.of(hyde.level().dimension()).birthCooldown());
            }
            return;
        }
        if (kin.recovery() > 0) {
            kin.recovery(kin.recovery() - 1);
            return;
        }
        if ((hyde.tickCount + hyde.getId()) % INTERVAL == 0) conceive(hyde);
    }

    /** The female looks for a mate. True when she is now carrying. */
    public static boolean conceive(HydeEntity female) {
        if (!(female.level() instanceof ServerLevel level) || !settled(female)) return false;
        var kin = female.kin();
        if (kin.sex(female.getUUID()) != Sex.FEMALE || kin.gestation() > 0 || kin.recovery() > 0) return false;
        Parent mother = parent(female);
        HydeEntity male = level.getEntitiesOfClass(HydeEntity.class, female.getBoundingBox().inflate(RANGE),
                        m -> m != female && settled(m) && pair(mother, parent(m))).stream()
                .min(Comparator.comparingDouble(female::distanceToSqr)).orElse(null);
        if (male == null) return false;
        var habitat = HydeHabitat.of(level.dimension());
        if (female.getRandom().nextFloat() >= habitat.conceiveChance()) return false;
        carry(female, male, habitat);
        return true;
    }

    /** She is carrying his young from now on; the cub's coat is settled here, while both are at hand. */
    public static void carry(HydeEntity female, HydeEntity male, HydeHabitat habitat) {
        var kin = female.kin();
        kin.gestation(Math.max(1, habitat.gestation()));
        kin.litter(male.getUUID(), habitat.cubPhenotype(female.phenotype(), male.phenotype(), female.getRandom()).id());
        kin.mate(male.getUUID());
        male.kin().mate(female.getUUID());
        hearts(female);
        hearts(male);
        tell(female, "expecting");
    }

    /** Live birth at the mother's side. False while there is no room for the cub. */
    public static boolean birth(HydeEntity mother) {
        if (!(mother.level() instanceof ServerLevel level) || !mother.owned()) return false;
        HydeEntity cub = ModEntityTypes.HYDE.get().create(level);
        if (cub == null) return false;
        cub.moveTo(mother.getX(), mother.getY(), mother.getZ(), mother.getYRot(), 0);
        cub.finalizeSpawn(level, level.getCurrentDifficultyAt(mother.blockPosition()), MobSpawnType.BREEDING, null);
        cub.setAge(0); // born today
        if (!level.noCollision(cub)) {
            cub.discard();
            return false;
        }
        var kin = mother.kin();
        cub.setPhenotype(kin.litterCoat().isEmpty() ? mother.phenotype() : HydePhenotype.fromId(kin.litterCoat()));
        cub.kin().sex(Sex.of(cub.getRandom()));
        cub.kin().role(Role.JUVENILE);
        cub.kin().parents(mother.getUUID(), kin.sire());
        cub.bornTo(mother.getOwnerUUID());
        level.addFreshEntity(cub);
        hearts(mother);
        tell(mother, "born");
        return true;
    }

    private static void hearts(HydeEntity hyde) {
        if (hyde.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.HEART, hyde.getX(), hyde.getY() + hyde.getBbHeight(), hyde.getZ(), 5, .5, .2, .5, 0);
    }

    private static void tell(HydeEntity hyde, String key) {
        if (hyde.getOwner() instanceof Player owner)
            owner.displayClientMessage(Component.translatable("message.merlins_inferno.hyde." + key, hyde.getDisplayName()), true);
    }
}
