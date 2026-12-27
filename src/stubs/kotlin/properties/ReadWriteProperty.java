package kotlin.properties; public interface ReadWriteProperty<T,V> { V getValue(T thisRef, kotlin.reflect.KProperty<?> p); void setValue(T thisRef, kotlin.reflect.KProperty<?> p, V value); }
