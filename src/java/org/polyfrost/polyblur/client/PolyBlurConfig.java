package org.polyfrost.polyblur.client;

import kotlin.jvm.functions.Function0;
import kotlin.jvm.internal.MutablePropertyReference0Impl;
import kotlin.jvm.internal.MutablePropertyReference1Impl;
import kotlin.properties.ReadWriteProperty;
import kotlin.reflect.KProperty;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.KtConfig;

/**
 * PolyBlur settings. The order here is the order on screen. Defaults apply only to options
 * the player has never saved; property names are the keys in polyblur.json, so renaming one
 * resets it for existing players.
 */
public final class PolyBlurConfig extends KtConfig {
    public static final PolyBlurConfig INSTANCE = new PolyBlurConfig();

    private static final ReadWriteProperty<KtConfig, Boolean> isEnabledOption;
    private static final ReadWriteProperty<KtConfig, Integer> blurTypeOption;
    private static final ReadWriteProperty<KtConfig, Float> unityStrengthOption;
    private static final ReadWriteProperty<KtConfig, Float> blurThresholdOption;
    private static final ReadWriteProperty<KtConfig, Float> shutterSoftnessOption;
    private static final ReadWriteProperty<KtConfig, Float> trailFadeOption;
    private static final ReadWriteProperty<KtConfig, Float> highlightStrengthOption;
    private static final ReadWriteProperty<KtConfig, Float> highlightBoostOption;
    private static final ReadWriteProperty<KtConfig, Boolean> blurHandOption;
    private static final ReadWriteProperty<KtConfig, Boolean> blurNametagsOption;
    private static final ReadWriteProperty<KtConfig, Integer> phosphorModeOption;
    private static final ReadWriteProperty<KtConfig, Float> strengthOption;
    private static final ReadWriteProperty<KtConfig, Float> handBlurStrengthOption;
    private static final ReadWriteProperty<KtConfig, Float> motionBlurSamplesOption;
    private static final ReadWriteProperty<KtConfig, Boolean> velocityBufferOption;
    private static final ReadWriteProperty<KtConfig, Boolean> translationParallaxOption;

    private PolyBlurConfig() {
        super("polyblur.json", "PolyBlur", Config.Category.COMBAT, "/assets/polyblur/polyblur_dark.svg");
    }

    static {
        // General
        isEnabledOption = toggle("Enabled", "Turns PolyBlur on or off.", true, "General")
                .provideDelegate(INSTANCE, property("isEnabled", "isEnabled()Z"));
        blurTypeOption = choice("Blur Type", "Unity blurs along camera movement. Phosphor blends old frames. Hybrid uses Unity for the world and Phosphor for your hand.", 1, "General",
                "Phosphor", "Unity", "Hybrid")
                .provideDelegate(INSTANCE, property("blurType", "getBlurType()I"));
        // Motion Blur
        unityStrengthOption = range("Blur Strength", "How long the motion blur is.", 3f, 1f, 10f, "Motion Blur")
                .provideDelegate(INSTANCE, property("unityStrength", "getUnityStrength()F"));
        blurThresholdOption = range("Blur Threshold", "Movement shorter than this many pixels stays sharp. 0 turns this off.", 10f, 0f, 20f, "Motion Blur")
                .provideDelegate(INSTANCE, property("blurThreshold", "getBlurThreshold()F"));
        // Trails
        shutterSoftnessOption = range("Shutter Softness", "0 gives even, solid trails. 100 fades both ends.", 40f, 0f, 100f, "Trails")
                .provideDelegate(INSTANCE, property("shutterSoftness", "getShutterSoftness()F"));
        trailFadeOption = range("Trail Fade", "Higher values give a bright head and a fading tail.", 5f, 0f, 100f, "Trails")
                .provideDelegate(INSTANCE, property("trailFade", "getTrailFade()F"));
        // Highlights
        highlightStrengthOption = range("Highlight Strength", "Keeps bright spots bright while they blur. 0 turns this off.", 135f, 0f, 1000f, "Highlights")
                .provideDelegate(INSTANCE, property("highlightStrength", "getHighlightStrength()F"));
        highlightBoostOption = range("Highlight Boost", "Gives near-white objects hotter trails. 0 turns this off.", 90f, 0f, 255f, "Highlights")
                .provideDelegate(INSTANCE, property("highlightBoost", "getHighlightBoost()F"));
        // Extras
        blurHandOption = toggle("Blur Hand", "Blurs your held item along with the world.", false, "Extras")
                .provideDelegate(INSTANCE, property("blurHand", "getBlurHand()Z"));
        blurNametagsOption = toggle("Blur Nametags", "When off, nametags stay sharp.", false, "Extras")
                .provideDelegate(INSTANCE, property("blurNametags", "getBlurNametags()Z"));
        // Phosphor
        phosphorModeOption = choice("Phosphor Mode", "How each frame blends with the previous one.", 2, "Phosphor",
                "Weighted Max", "Linear Mix", "Alpha Decay")
                .provideDelegate(INSTANCE, property("phosphorMode", "getPhosphorMode()I"));
        strengthOption = range("Phosphor Strength", "How long frames linger.", 3f, 1f, 10f, "Phosphor")
                .provideDelegate(INSTANCE, property("strength", "getStrength()F"));
        handBlurStrengthOption = range("Hand Phosphor Strength", "How long your held item lingers in Hybrid mode.", 5f, 1f, 10f, "Phosphor")
                .provideDelegate(INSTANCE, property("handBlurStrength", "getHandBlurStrength()F"));
        // Performance
        motionBlurSamplesOption = range("Blur Quality", "Maximum samples per pass. Higher is smoother and costs more FPS.", 8f, 4f, 64f, "Performance")
                .provideDelegate(INSTANCE, property("motionBlurSamples", "getMotionBlurSamples()F"));
        velocityBufferOption = toggle("Velocity Buffer", "Tracks per-pixel movement. Ignored while shaders are on.", true, "Performance")
                .provideDelegate(INSTANCE, property("velocityBuffer", "getVelocityBuffer()Z"));
        translationParallaxOption = toggle("Translation Parallax", "Also blurs when you walk, not only when you turn.", true, "Performance")
                .provideDelegate(INSTANCE, property("translationParallax", "getTranslationParallax()Z"));

        hide("unityStrength", "getUnityStrength()F", () -> type() == 0);
        hide("blurThreshold", "getBlurThreshold()F", () -> type() == 0);
        hide("shutterSoftness", "getShutterSoftness()F", () -> type() == 0);
        hide("trailFade", "getTrailFade()F", () -> type() == 0);
        hide("highlightStrength", "getHighlightStrength()F", () -> type() == 0);
        hide("highlightBoost", "getHighlightBoost()F", () -> type() == 0);
        hide("blurNametags", "getBlurNametags()Z", () -> type() == 0);
        hide("blurHand", "getBlurHand()Z", () -> type() == 2);
        hide("phosphorMode", "getPhosphorMode()I", () -> type() == 1);
        hide("strength", "getStrength()F", () -> type() != 0);
        hide("handBlurStrength", "getHandBlurStrength()F", () -> type() != 2);
        hide("motionBlurSamples", "getMotionBlurSamples()F", () -> type() == 0);
        hide("velocityBuffer", "getVelocityBuffer()Z", () -> true);
        hide("translationParallax", "getTranslationParallax()Z", () -> true);
    }

    public boolean isEnabled() {
        return isEnabledOption.getValue(this, null);
    }

    public void setEnabled(boolean value) {
        isEnabledOption.setValue(this, null, value);
    }

    public int getBlurType() {
        return blurTypeOption.getValue(this, null);
    }

    public void setBlurType(int value) {
        blurTypeOption.setValue(this, null, value);
    }

    public float getUnityStrength() {
        return unityStrengthOption.getValue(this, null);
    }

    public void setUnityStrength(float value) {
        unityStrengthOption.setValue(this, null, value);
    }

    public float getBlurThreshold() {
        return blurThresholdOption.getValue(this, null);
    }

    public void setBlurThreshold(float value) {
        blurThresholdOption.setValue(this, null, value);
    }

    public float getShutterSoftness() {
        return shutterSoftnessOption.getValue(this, null);
    }

    public void setShutterSoftness(float value) {
        shutterSoftnessOption.setValue(this, null, value);
    }

    public float getTrailFade() {
        return trailFadeOption.getValue(this, null);
    }

    public void setTrailFade(float value) {
        trailFadeOption.setValue(this, null, value);
    }

    public float getHighlightStrength() {
        return highlightStrengthOption.getValue(this, null);
    }

    public void setHighlightStrength(float value) {
        highlightStrengthOption.setValue(this, null, value);
    }

    public float getHighlightBoost() {
        return highlightBoostOption.getValue(this, null);
    }

    public void setHighlightBoost(float value) {
        highlightBoostOption.setValue(this, null, value);
    }

    public boolean getBlurHand() {
        return blurHandOption.getValue(this, null);
    }

    public void setBlurHand(boolean value) {
        blurHandOption.setValue(this, null, value);
    }

    public boolean getBlurNametags() {
        return blurNametagsOption.getValue(this, null);
    }

    public void setBlurNametags(boolean value) {
        blurNametagsOption.setValue(this, null, value);
    }

    public int getPhosphorMode() {
        return phosphorModeOption.getValue(this, null);
    }

    public void setPhosphorMode(int value) {
        phosphorModeOption.setValue(this, null, value);
    }

    public float getStrength() {
        return strengthOption.getValue(this, null);
    }

    public void setStrength(float value) {
        strengthOption.setValue(this, null, value);
    }

    public float getHandBlurStrength() {
        return handBlurStrengthOption.getValue(this, null);
    }

    public void setHandBlurStrength(float value) {
        handBlurStrengthOption.setValue(this, null, value);
    }

    public float getMotionBlurSamples() {
        return motionBlurSamplesOption.getValue(this, null);
    }

    public void setMotionBlurSamples(float value) {
        motionBlurSamplesOption.setValue(this, null, value);
    }

    public boolean getVelocityBuffer() {
        return velocityBufferOption.getValue(this, null);
    }

    public void setVelocityBuffer(boolean value) {
        velocityBufferOption.setValue(this, null, value);
    }

    public boolean getTranslationParallax() {
        return translationParallaxOption.getValue(this, null);
    }

    public void setTranslationParallax(boolean value) {
        translationParallaxOption.setValue(this, null, value);
    }

    private static int type() {
        return INSTANCE.getBlurType();
    }

    private static KProperty<?> property(String name, String getter) {
        return new MutablePropertyReference1Impl(PolyBlurConfig.class, name, getter, 0);
    }

    private static void hide(String name, String getter, Function0<Boolean> condition) {
        INSTANCE.hideIf(new MutablePropertyReference0Impl(INSTANCE, PolyBlurConfig.class, name, getter, 0), condition);
    }

    // The masks mark which optional arguments of OneConfig's Kotlin builders are left at their defaults.
    private static KtConfig.Provider<Boolean> toggle(String name, String description, boolean def, String section) {
        return KtConfig.switch$default(INSTANCE, name, def, null, description, null, null,
                "General", null, section, null, 692, null);
    }

    private static KtConfig.Provider<Float> range(String name, String description, float def, float min, float max,
                                                  String section) {
        return KtConfig.slider$default(INSTANCE, name, def, null, description, null, null,
                "General", null, section, null, null, null, min, max, 1f, null, 36532, null);
    }

    private static KtConfig.Provider<Integer> choice(String name, String description, int def, String section,
                                                     String... options) {
        return KtConfig.dropdown$default(INSTANCE, options, def, name, description, "General", section, 0, null);
    }
}
