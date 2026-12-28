package io.github.odieusg.hoardersorder.paper;

import io.github.odieusg.hoardersorder.core.ItemFacts;
import io.github.odieusg.hoardersorder.core.StackOps;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reaches Minecraft's own item stacks on Paper. Bukkit's API can't remove an item's durability or read every
 * component change on every version from 1.21.1 up, so this looks the few needed methods up by their Mojang names
 * (Paper runs with Mojang names since 1.20.5) once at start-up. If anything is missing, {@link #load()} fails and
 * the plugin reports it instead of guessing.
 */
final class Nms {
    private final Class<?> craftItemStack;
    private final Field handle;
    private final Field craftDelegate;
    private final Method asBukkitCopy;
    private final Method getPrototype;
    private final Method getComponentsPatch;
    private final Method getItem;
    private final Method getCount;
    private final Method setCount;
    private final Method getMaxStackSize;
    private final Method isEmpty;
    private final Method copyWithCount;
    private final Method set;
    private final Method remove;
    private final Method patchSplit;
    private final Method splitAdded;
    private final Method splitRemoved;
    private final Method mapKeySet;
    private final Method mapGet;
    private final Method mapHas;
    private final Object componentRegistry;
    private final Object itemRegistry;
    private final Method componentKey;
    private final Method itemKey;
    private final Object maxStackSize;
    private final Object maxDamage;
    private final Object enchantments;

    private Nms() throws ReflectiveOperationException {
        craftItemStack = Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack");
        handle = craftItemStack.getDeclaredField("handle");
        handle.setAccessible(true);
        Field delegate = null;
        try {
            delegate = org.bukkit.inventory.ItemStack.class.getDeclaredField("craftDelegate");
            delegate.setAccessible(true);
        } catch (NoSuchFieldException ignored) {
            // Older Paper: a plain Bukkit stack is never a live Minecraft stack.
        }
        craftDelegate = delegate;
        Class<?> stack = handle.getType();
        // The parameter type changed in 26.3 (ItemStack to ItemInstance), so match any that accepts a stack.
        Method copy = null;
        for (Method method : craftItemStack.getMethods()) {
            if (method.getName().equals("asBukkitCopy") && method.getParameterCount() == 1
                    && method.getParameterTypes()[0].isAssignableFrom(stack)) {
                copy = method;
            }
        }
        if (copy == null) {
            throw new NoSuchMethodException("CraftItemStack.asBukkitCopy");
        }
        asBukkitCopy = copy;
        getPrototype = stack.getMethod("getPrototype");
        getComponentsPatch = stack.getMethod("getComponentsPatch");
        getItem = stack.getMethod("getItem");
        getCount = stack.getMethod("getCount");
        setCount = stack.getMethod("setCount", int.class);
        getMaxStackSize = stack.getMethod("getMaxStackSize");
        isEmpty = stack.getMethod("isEmpty");
        copyWithCount = stack.getMethod("copyWithCount", int.class);
        Class<?> componentType = Class.forName("net.minecraft.core.component.DataComponentType");
        set = stack.getMethod("set", componentType, Object.class);
        remove = stack.getMethod("remove", componentType);
        // split() is the one way to list a patch that every version from 1.21.1 to 26.x has.
        patchSplit = Class.forName("net.minecraft.core.component.DataComponentPatch").getMethod("split");
        Class<?> splitResult = patchSplit.getReturnType();
        splitAdded = splitResult.getMethod("added");
        splitRemoved = splitResult.getMethod("removed");
        Class<?> map = Class.forName("net.minecraft.core.component.DataComponentMap");
        mapKeySet = map.getMethod("keySet");
        mapGet = map.getMethod("get", componentType);
        mapHas = map.getMethod("has", componentType);
        Class<?> registries = Class.forName("net.minecraft.core.registries.BuiltInRegistries");
        componentRegistry = registries.getField("DATA_COMPONENT_TYPE").get(null);
        itemRegistry = registries.getField("ITEM").get(null);
        // Looked up on the registry objects, not by class name: on 1.21.x Paper still treats some plugin class
        // names as Spigot's, and Spigot's "Registry" is a different Mojang class.
        componentKey = publicMethod(componentRegistry.getClass(), "getKey", Object.class);
        itemKey = publicMethod(itemRegistry.getClass(), "getKey", Object.class);
        Class<?> components = Class.forName("net.minecraft.core.component.DataComponents");
        maxStackSize = components.getField("MAX_STACK_SIZE").get(null);
        maxDamage = components.getField("MAX_DAMAGE").get(null);
        enchantments = components.getField("ENCHANTMENTS").get(null);
    }

    /** A public method, found through a public class or interface so it can be called. */
    private static Method publicMethod(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            if (java.lang.reflect.Modifier.isPublic(c.getModifiers())) {
                try {
                    return c.getMethod(name, parameters);
                } catch (NoSuchMethodException ignored) {
                    // try the superclass
                }
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }

    static Nms load() throws ReflectiveOperationException {
        return new Nms();
    }

    /** The live Minecraft stack behind a Bukkit stack, or null when there is none (or it's empty). */
    Object handle(org.bukkit.inventory.ItemStack bukkit) {
        try {
            Object craft = bukkit;
            if (!craftItemStack.isInstance(craft) && craftDelegate != null && bukkit != null) {
                craft = craftDelegate.get(bukkit);
            }
            if (!craftItemStack.isInstance(craft)) {
                return null;
            }
            Object nms = handle.get(craft);
            return nms == null || (boolean) isEmpty.invoke(nms) ? null : nms;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    org.bukkit.inventory.ItemStack toBukkit(Object nms) {
        return (org.bukkit.inventory.ItemStack) call(asBukkitCopy, null, nms);
    }

    ItemFacts facts(Object nms) {
        Object prototype = call(getPrototype, nms);
        Set<String> patch = new HashSet<>();
        Object split = call(patchSplit, call(getComponentsPatch, nms));
        for (Object type : (Set<?>) call(mapKeySet, call(splitAdded, split))) {
            patch.add(String.valueOf(call(componentKey, componentRegistry, type)));
        }
        for (Object type : (Set<?>) call(splitRemoved, split)) {
            patch.add("!" + call(componentKey, componentRegistry, type));
        }
        Object prototypeMax = call(mapGet, prototype, maxStackSize);
        return new ItemFacts(
                String.valueOf(call(itemKey, itemRegistry, call(getItem, nms))),
                prototypeMax == null ? 1 : (Integer) prototypeMax,
                (boolean) call(mapHas, prototype, maxDamage),
                (int) call(getCount, nms),
                (int) call(getMaxStackSize, nms),
                patch
        );
    }

    boolean isGear(Object nms) {
        return (boolean) call(mapHas, call(getPrototype, nms), maxDamage);
    }

    final StackOps<Object> ops = new StackOps<>() {
        @Override
        public Object copyWithCount(Object stack, int count) {
            return call(copyWithCount, stack, count);
        }

        @Override
        public void setCount(Object stack, int count) {
            call(setCount, stack, count);
        }

        @Override
        public void toStackable(Object stack, int max) {
            call(set, stack, maxStackSize, max);
            if (isGear(stack)) {
                call(remove, stack, maxDamage);
            }
        }

        @Override
        public void toNormal(Object stack) {
            reset(stack, maxStackSize);
            reset(stack, maxDamage);
        }

        @Override
        public void clean(Object stack, boolean keepEnchantments) {
            Object split = call(patchSplit, call(getComponentsPatch, stack));
            List<Object> types = new ArrayList<>((Set<?>) call(mapKeySet, call(splitAdded, split)));
            types.addAll((Set<?>) call(splitRemoved, split));
            for (Object type : types) {
                if (type == maxStackSize || type == maxDamage || (keepEnchantments && type == enchantments)) {
                    continue;
                }
                reset(stack, type);
            }
        }
    };

    /** Sets a component back to the item's default. */
    private void reset(Object stack, Object type) {
        call(set, stack, type, call(mapGet, call(getPrototype, stack), type));
    }

    private static Object call(Method method, Object target, Object... arguments) {
        try {
            return method.invoke(target, arguments);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Hoarder's Order could not call " + method.getName(), exception);
        }
    }
}
