package com.example.auratrainer;

import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

import java.nio.file.Path;

@Mod(modid = MainMod.MODID, name = MainMod.NAME, version = MainMod.VERSION,
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class MainMod {
    public static final String MODID = "auratrainer";
    public static final String NAME = "Aura Trainer";
    public static final String VERSION = "1.0.0";

    private Path configDir;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // В 1.8.9 нет FMLPaths: папку config выдаёт сам Forge
        configDir = event.getModConfigurationDirectory().toPath();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        AuraConfig.load(configDir);
        FriendManager.load(configDir);
        KeyBindings.register();

        AuraTrainer trainer = new AuraTrainer();
        MinecraftForge.EVENT_BUS.register(trainer);
        MinecraftForge.EVENT_BUS.register(new KeyBindings(trainer));
        MinecraftForge.EVENT_BUS.register(new HudRenderer(trainer));
        ClientCommandHandler.instance.registerCommand(new FriendsCommand());
    }
}
