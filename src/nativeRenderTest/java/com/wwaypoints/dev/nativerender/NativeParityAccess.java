package com.wwaypoints.dev.nativerender;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/** Test-only access without introducing split packages across loader modules. */
public final class NativeParityAccess {
    private NativeParityAccess() { }

    public static Object read(Object owner, String name) {
        try {
            return field(owner.getClass(), name).get(owner);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot inspect " + name, failure);
        }
    }

    public static void write(Object owner, String name, Object value) {
        try {
            field(owner.getClass(), name).set(owner, value);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot prepare " + name, failure);
        }
    }

    public static Object invoke(Object owner, String name, Class<?>[] parameters, Object... arguments) {
        Class<?> type = owner instanceof Class<?> staticType ? staticType : owner.getClass();
        try {
            Method method = method(type, name, parameters);
            return method.invoke(owner instanceof Class<?> ? null : owner, arguments);
        } catch (InvocationTargetException failure) {
            throw new IllegalStateException("Native scenario failed in " + name, failure.getCause());
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot invoke " + name, failure);
        }
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException absentHere) {
                // The production screen may inherit this field from a compatibility base.
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    private static Method method(Class<?> type, String name, Class<?>[] parameters) throws NoSuchMethodException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Method method = current.getDeclaredMethod(name, parameters);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException absentHere) {
                // Search inherited lifecycle methods without guessing overloads.
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }
}
