package fr.mountain;

import net.minecraft.core.*;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

/** Everything built on the big mountains: villages, lifts, courses, crags, canyons and trails. */
final class Village {
    static void build(WorldGenLevel level, int x0, int z0, long seed) {
        Resort d = null;
        for (int[] c : new int[][] {{0, 0}, {15, 0}, {0, 15}, {15, 15}}) {
            if (d == null) {
                d = Lattice.at(seed, x0 + c[0], z0 + c[1]);
            }
        }
        if (d == null) {
            return;
        }
        d.ready();
        VillageStreets.streets(level, x0, z0, seed, d);
        for (var s : d.planned(x0 >> 4, z0 >> 4)) {
            int y = s.y() == -999 ? Landmarks.ground(seed, s.x(), s.z()) : s.y();
            Building b = new Building(level, x0, z0, s.x(), y, s.z(), s.dir(), seed);
            b.style = Style.of(d);
            struct(b, d, s);
            b.finish();
        }
        SportSites.courses(level, x0, z0, seed, d);
        Slopeside.build(level, x0, z0, seed, d);
        Stations.pylons(level, x0, z0, seed, d);
        if (d.liftPlans.coaster() != null) {
            d.liftPlans.coaster().posts(level, x0, z0, seed);
        }
    }

    static void struct(Building b, Resort d, Resort.Struct s) {
        boolean snow = !d.summerKind() && near(d, s) < 2;
        switch (s.kind()) {
            case "chalet_a" -> {
                Houses.chalet(b, 5, 5, s.arg() & 3, true);
                Houses.garden(b, snow);
            }
            case "chalet_b" -> {
                Houses.chalet(b, 6, 6, s.arg() + 1 & 3, true);
                Houses.garden(b, snow);
            }
            case "chalet_c" -> {
                Houses.chalet(b, 4, 5, s.arg() + 2 & 3, false);
                Houses.garden(b, snow);
            }
            case "ski_chalet" -> {
                Houses.chalet(b, 5, 5, s.arg() & 3, true);
                b.sign(2, 2, 6, Building.S, DyeColor.WHITE, "Chalet", s.name(), "Ski in, ski out", "");
            }
            case "town_hall" -> Houses.townhall(b, d);
            case "shop" -> VillageShops.shop(b, d, !d.summerKind() && near(d, s) < 2);
            case "hotel" -> Houses.hotel(b, d);
            case "village_restaurant", "restaurant" -> VillageShops.restaurant(b, s.name());
            case "school" -> VillageShops.school(b);
            case "gym" -> VillageShops.climbingGym(b);
            case "helipad", "heli_drop" -> SportSites.helipad(b, s.kind().equals("heli_drop"));
            case "canyon_base" -> SportSites.canyonBase(b, d);
            case "raft_base" -> SportSites.raftBase(b, s);
            case "tent" -> VillageStreets.tent(b, s.arg());
            case "street_light" -> VillageStreets.streetlight(b);
            case "fir" -> VillageStreets.fir(b);
            case "planter" -> VillageStreets.planter(b);
            case "bandstand" -> VillageShops.stall(b);
            case "snowmobiles" -> VillageShops.rental(b, d);
            case "bike_shop" -> VillageShops.bikes(b);
            case "place" -> VillageStreets.square(b, d, s.arg());
            case "lift_station" -> Stations.build(b, d, s);
            case "start_hut" -> SportSites.startHut(b, s);
            case "crag" -> SportSites.crag(b, d.crags.get(s.arg()), d);
            case "bench" -> SportSites.bench(b);
            case "cairn" -> {
                b.onGround(0, 1, 0, Blocks.MOSSY_COBBLESTONE);
                b.onGround(0, 2, 0, Blocks.COBBLESTONE);
                b.onGround(0, 3, 0, Blocks.COBBLESTONE_WALL);
                b.onGround(1, 1, 0, Blocks.COBBLESTONE_SLAB);
            }
            case "waymark" -> SportSites.waymark(b, d, s);
            case "abseil_anchor", "ski_jump" -> SportSites.ledge(b, s);
            case "canyon_entry" -> SportSites.canyonGate(b, d, s);
            case "canyon_exit" -> {
                BlockPos p = b.at(0, 0, 0);
                b.board(p.atY(b.ground(0, 0) + 1), Building.S, 4, "↩", "Way out", s.name(), 0);
                int[] r = ResortWaters.rungs(b.seed, d.paths.get(s.arg() - 1));
                if (r != null) {
                    Landmarks.ladder(b.level, b.x0, b.z0, new int[] {r[0], r[1], r[2], r[3], (r[4] + 2) & 3});
                }
            }
            case "takeoff" -> SummitSites.takeoff(b, s.name());
            case "target" -> SummitSites.target(b);
            case "cross" -> SportSites.summitCross(b, s.name());
            case "orientation_table" -> SportSites.table(b, d);
            case "summit" -> SportSites.lookout(b, d, s.arg());
            case "refuge" -> MountainHuts.refuge(b, s.name(), b.oy);
            case "camp" -> SportSites.camp(b, s);
            case "coaster" -> {
                if (d.liftPlans.coaster() != null) {
                    Coaster.station(b, d.liftPlans.coaster().site);
                }
            }
            case "zip_top" -> Zipline.deck(b, s, true);
            case "zip_foot" -> Zipline.deck(b, s, false);
            case "first_aid" -> Outbuildings.firstAid(b);
            case "garage" -> Outbuildings.garage(b);
            case "biathlon" -> Outbuildings.range(b);
            default -> {
            }
        }
    }

    /** Index of the village a building belongs to. */
    static int near(Resort d, Resort.Struct s) {
        int best = 0;
        double bd = 1e9;
        for (int v = 0; v < 3; v++) {
            double q = Math.hypot(d.villages[v][0] - s.x(), d.villages[v][1] - s.z());
            if (q < bd) {
                bd = q;
                best = v;
            }
        }
        return best;
    }

}
