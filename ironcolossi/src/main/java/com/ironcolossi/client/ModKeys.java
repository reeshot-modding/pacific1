package com.ironcolossi.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class ModKeys {
    public static final String CATEGORY = "key.categories.ironcolossi";
    public static final KeyMapping[] WEAPONS = {
            key("punch", GLFW.GLFW_KEY_Z),
            key("plasma", GLFW.GLFW_KEY_X),
            key("blade", GLFW.GLFW_KEY_C),
            key("missiles", GLFW.GLFW_KEY_V),
            key("stomp", GLFW.GLFW_KEY_B),
    };

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.ironcolossi." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    private ModKeys() {}
}
