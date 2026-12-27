package org.polyfrost.polyblur.client;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import net.minecraft.unmapped.C_37925375;
import org.lwjgl.opengl.GL11;

/** Render-thread only. Pair compatibility GL attributes with the 1.8 state manager's scalar caches.
 * Texture units/bindings are restored through the manager, not by rolling back its texture table.
 */
final class TagState {
    private static final int CURRENT=1, LIGHTING=64, FOG=128, DEPTH=256, ENABLE=8192, COLOR=16384;
    private static final ArrayList<Slot> slots = new ArrayList<>();
    private static int unit, texture;
    private static boolean initialized, foundLighting;

    // Some remappers discard InnerClasses metadata. Recognize a direct capability
    // switch by its (GL enum, enabled) pair even if the inner name was flattened.
    private static int capability(Object value) throws IllegalAccessException {
        int id=-1, ints=0, bools=0;
        for(Field field:value.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            if(field.getType()==boolean.class) bools++;
            else if(field.getType()==int.class && field.trySetAccessible()) {
                ints++; id=field.getInt(value);
            } else return -1;
        }
        return ints==1 && bools==1 ? id : -1;
    }

    private static final class Slot {
        final Field field;
        final Object owner;
        final Class<?> kind;
        int bits;
        Slot(Field field,Object owner) {
            this.field=field; this.owner=owner; kind=field.getType();
        }
        void save() throws IllegalAccessException {
            if(kind==boolean.class) bits=field.getBoolean(owner)?1:0;
            else if(kind==float.class) bits=Float.floatToRawIntBits(field.getFloat(owner));
            else bits=field.getInt(owner);
        }
        void restore() throws IllegalAccessException {
            if(kind==boolean.class) field.setBoolean(owner,bits!=0);
            else if(kind==float.class) field.setFloat(owner,Float.intBitsToFloat(bits));
            else field.setInt(owner,bits);
        }
    }

    // Locate only state records owned by GlStateManager. No static scalar writes,
    // texture arrays, dynamic mod objects or unrelated game classes.
    private static void find(Class<?> type,Object owner,int level,IdentityHashMap<Object,Boolean> seen)
            throws IllegalAccessException {
        for (Field f:type.getDeclaredFields()) {
            int mods=f.getModifiers();
            if (Modifier.isStatic(mods)!=(owner==null) || f.isSynthetic()) continue;
            Class<?> t=f.getType();
            if(owner!=null && !Modifier.isFinal(mods) &&
               (t==boolean.class || t==float.class || t==int.class)) {
                if(f.trySetAccessible()) slots.add(new Slot(f,owner));
            } else if(level<2 && !t.isArray() && !t.isEnum() &&
                    t.getPackageName().equals(C_37925375.class.getPackageName()) &&
                    f.trySetAccessible()) {
                Object child=f.get(owner);
                if(child==null || seen.put(child,true)!=null) continue;
                int cap=capability(child);
                if(cap==0x0B50) foundLighting=true;
                if(cap>=0 || t.getDeclaringClass()==C_37925375.class ||
                   t.getName().startsWith(C_37925375.class.getName()+"$"))
                    find(t,child,level+1,seen);
            }
        }
    }

    static boolean available() {
        try {
            if(!initialized) {
                find(C_37925375.class,null,0,new IdentityHashMap<>());
                initialized=true;
            }
            return foundLighting && !slots.isEmpty();
        } catch(ReflectiveOperationException | SecurityException e) {
            initialized=true; slots.clear(); return false;
        }
    }
    static boolean push() {
        if(!available()) return false;
        try {
            for(int i=0;i<slots.size();i++) slots.get(i).save();
        } catch(ReflectiveOperationException | SecurityException e) {
            initialized=true; slots.clear(); return false;
        }
        unit=GL11.glGetInteger(0x84E0);
        texture=GL11.glGetInteger(0x8069);
        GL11.glPushAttrib(CURRENT|LIGHTING|FOG|DEPTH|ENABLE|COLOR);
        return true;
    }

    static void pop() {
        C_37925375.m_79158255(unit);
        C_37925375.m_20466433(texture);
        GL11.glPopAttrib();
        try {
            for(int i=0;i<slots.size();i++) slots.get(i).restore();
        } catch(IllegalAccessException e) {
            throw new IllegalStateException("Could not restore renderer state",e);
        }
    }
}
