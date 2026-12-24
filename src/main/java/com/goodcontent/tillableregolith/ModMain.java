package com.goodcontent.tillableregolith;

import com.goodcontent.tillableregolith.compat.RegolithFarmlandPalette;
import com.goodcontent.tillableregolith.compat.RegolithFarmlandTilling;
import com.goodcontent.tillableregolith.gametest.SourceberryFarmlandGameTests;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ModMain.MOD_ID)
public final class ModMain {
    public static final String MOD_ID = "tillable_regolith";

    public ModMain() {
        com.goodcontent.tillableregolith.diagnostics.RuntimeDiagnostics.initialize();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        RegolithFarmlandPalette.BLOCKS.register(bus);
        RegolithFarmlandPalette.ITEMS.register(bus);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(RegolithFarmlandTilling.class);
        bus.addListener(this::registerTests);
    }
    private void registerTests(RegisterGameTestsEvent event) {
        event.register(SourceberryFarmlandGameTests.class);
    }
}
