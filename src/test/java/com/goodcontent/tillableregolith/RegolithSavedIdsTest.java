package com.goodcontent.tillableregolith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.goodcontent.tillableregolith.compat.RegolithFarmlandDefinitions;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class RegolithSavedIdsTest {
    @Test void publishedBlockAndItemPathsAreNotRenamedAccidentally() {
        // These are the persisted IDs, not expectations derived from today's stems or assets.
        var known = Set.of("tillable_regolith:beige_limestone_tillable_regolith", "tillable_regolith:conglomerate_tillable_regolith",
            "tillable_regolith:dolomite_tillable_regolith", "tillable_regolith:gabbro_tillable_regolith",
            "tillable_regolith:granodiorite_tillable_regolith", "tillable_regolith:grey_limestone_tillable_regolith",
            "tillable_regolith:kimberlite_tillable_regolith", "tillable_regolith:limestone_tillable_regolith",
            "tillable_regolith:mudstone_tillable_regolith", "tillable_regolith:phyllite_tillable_regolith",
            "tillable_regolith:quartzite_tillable_regolith", "tillable_regolith:rhyolite_tillable_regolith",
            "tillable_regolith:sandstone_tillable_regolith", "tillable_regolith:siltstone_tillable_regolith",
            "tillable_regolith:slate_tillable_regolith", "tillable_regolith:stone_tillable_regolith", "tillable_regolith:white_granite_tillable_regolith");
        var registeredPaths = RegolithFarmlandDefinitions.entries().stream()
            .map(entry -> entry.farmlandId().toString()).collect(Collectors.toUnmodifiableSet());
        assertEquals(known, registeredPaths, "A path change requires an explicit existing-world and inventory migration decision");
    }
}
