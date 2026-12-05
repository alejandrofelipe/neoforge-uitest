// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import java.lang.reflect.Field;

/** Reflection helpers. NeoForge 1.21.1 runs with Mojang names, in dev and in production alike. */
public final class Reflect {
  private Reflect() {}

  /**
   * @param owner the declaring class
   * @param name  the field name (Mojang mappings)
   * @return the accessible field
   * @throws IllegalStateException when it is missing
   */
  public static Field field(Class<?> owner, String name) {
    try {
      Field field = owner.getDeclaredField(name);
      field.setAccessible(true);
      return field;
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("uitest: " + owner.getSimpleName() + " has no field " + name, e);
    }
  }
}
