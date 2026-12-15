package com.ironcolossi.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class ModKeys {
    public static final String CATEGORY = "key.categories.ironcolossi";
    public static final KeyMapping[] WEAPONS = {
            key("weapon1", GLFW.GLFW_KEY_Z),
            key("weapon2", GLFW.GLFW_KEY_X),
            key("weapon3", GLFW.GLFW_KEY_C),
            key("weapon4", GLFW.GLFW_KEY_V),
            key("weapon5", GLFW.GLFW_KEY_B),
    };
    /** On foot: climb into the nearest mech. In a mech: lock onto the kaiju nearest your crosshair (press again to release). */
    public static final KeyMapping BOARD = key("board", GLFW.GLFW_KEY_R);
    /** Cockpit menu: weapon loadout and paint. */
    public static final KeyMapping INTERIOR = key("interior", GLFW.GLFW_KEY_I);
    /** Dodge toward the direction you're steering (double-tapping a movement key also dodges). Unbound by default. */
    public static final KeyMapping DODGE = new KeyMapping("key.ironcolossi.dodge", KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY);
    public static final KeyMapping CAMERA = key("camera", GLFW.GLFW_KEY_G);
    public static final KeyMapping LOCK = key("lock", GLFW.GLFW_KEY_Y);
    public static final KeyMapping FREE_LOOK = key("free_look", GLFW.GLFW_KEY_LEFT_ALT);
    /** Cinematic camera: orbit / low tracking / flyby / off. */
    public static final KeyMapping CINEMA = key("cinema", GLFW.GLFW_KEY_H);

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.ironcolossi." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    private ModKeys() {}
}
