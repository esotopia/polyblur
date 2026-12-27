package org.polyfrost.oneconfig.api.config.v1;
import kotlin.reflect.KProperty;
public class KtConfig extends Config {
    public KtConfig(String id, String title, Config.Category category, String icon) {}
    public static class Provider<T> { public kotlin.properties.ReadWriteProperty<KtConfig,T> provideDelegate(KtConfig c, KProperty<?> p){return null;} }
    public static Provider<Boolean> switch$default(KtConfig c, String name, boolean def, String nameKey, String description, String descriptionKey,
            String icon, String category, String categoryKey, String subcategory, String subcategoryKey, int mask, Object marker){return null;}
    public static Provider<Float> slider$default(KtConfig c, String name, float def, String nameKey, String description, String descriptionKey,
            String icon, String category, String categoryKey, String subcategory, String subcategoryKey, String unit, String unitKey,
            float min, float max, float step, ValueFormatter formatter, int mask, Object marker){return null;}
    public static Provider<Integer> dropdown$default(KtConfig c, String[] options, int def, String name, String description,
            String category, String subcategory, int mask, Object marker){return null;}
    public final void hideIf(KProperty<?> option, kotlin.jvm.functions.Function0<Boolean> condition){}
}
