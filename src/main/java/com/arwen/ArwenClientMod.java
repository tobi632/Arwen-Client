text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public class ArwenClientMod implements ClientModInitializer {
	public static final double MIN_HITBOX = 0.0;
	public static final double MAX_HITBOX = 10.0;

	private static KeyBinding menuKey;
	public static boolean fullbrightEnabled = false;
	public static boolean hitboxEnabled = false;
	public static double hitboxSize = 1.00;
	private static Double previousGamma = null;

	@Override
	public void onInitializeClient() {
		menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.arwen-client.menu",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_RIGHT_SHIFT,
				"category.arwen-client"
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (menuKey.wasPressed()) {
				if (client.player != null && client.currentScreen == null) {
					client.setScreen(new ArwenMenuScreen());
				}
			}
			applyFullbright(client);
		});
	}

	public static void setHitboxSize(double value) {
		hitboxSize = Math.max(
