package com.example.adaptivestalker;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public class StalkerConfig {
    public static double baseHealth = 60.0D;
    public static double baseDamage = 6.0D;
    public static double huntRange = 64.0D;
    public static double maxResistance = 0.8D;
    public static int spawnWeight = 2;
    public static boolean canDig = true;
    public static boolean canPlaceBlocks = true;
    public static boolean canTeleport = true;
    public static boolean dropBrokenBlocks = false;
    public static boolean showMessages = true;
    public static boolean bossBar = true;

    public static void load(File file) {
        Configuration c = new Configuration(file);
        c.load();
        String g = "stalker";
        baseHealth = c.get(g, "baseHealth", 60.0D, "Vida inicial (cada nivel de evolucao soma +8)").getDouble(60.0D);
        baseDamage = c.get(g, "baseDamage", 6.0D, "Dano inicial (cada nivel soma +1.5)").getDouble(6.0D);
        huntRange = c.get(g, "huntRange", 64.0D, "Distancia em blocos em que ele te sente").getDouble(64.0D);
        maxResistance = c.get(g, "maxResistance", 0.8D, "Resistencia maxima a um tipo de dano (0.0 a 0.95)").getDouble(0.8D);
        spawnWeight = c.get(g, "spawnWeight", 2, "Peso de spawn natural no overworld (0 = nao nasce sozinho)").getInt(2);
        canDig = c.get(g, "canDig", true, "Pode quebrar blocos para chegar em voce").getBoolean(true);
        canPlaceBlocks = c.get(g, "canPlaceBlocks", true, "Pode colocar blocos (pilar) para subir ate voce").getBoolean(true);
        canTeleport = c.get(g, "canTeleport", true, "Pode aprender a se teleportar").getBoolean(true);
        dropBrokenBlocks = c.get(g, "dropBrokenBlocks", false, "Blocos quebrados por ele dropam itens").getBoolean(false);
        showMessages = c.get(g, "showMessages", true, "Mostra no chat o que ele aprendeu").getBoolean(true);
        bossBar = c.get(g, "bossBar", true, "Mostra barra de vida de boss").getBoolean(true);
        if (maxResistance > 0.95D) maxResistance = 0.95D;
        if (c.hasChanged()) c.save();
    }
}
