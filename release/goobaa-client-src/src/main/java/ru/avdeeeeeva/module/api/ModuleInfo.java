package ru.avdeeeeeva.module.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE})
@Environment(EnvType.CLIENT)
public @interface ModuleInfo {
   String name();

   String desc() default "The module has no description";

   Category category();

   Subcategory subcategory() default Subcategory.BASE;

   int key() default -1;

   boolean autoEnabled() default false;

   boolean allowDisable() default true;

   boolean hidden() default false;
}
